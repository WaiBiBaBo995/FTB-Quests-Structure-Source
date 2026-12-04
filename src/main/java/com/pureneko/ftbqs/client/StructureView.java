// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pureneko.ftbqs.FTBQS;
import com.pureneko.ftbqs.Limits;
import com.pureneko.ftbqs.server.TemplateValidation;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;

/** An immutable block view: no entities, redstone, chunk placement or block-entity ticking. */
public final class StructureView implements BlockAndTintGetter {
  private record Block(BlockPos pos, BlockState state) {}

  private final Map<BlockPos, BlockState> states = new HashMap<>();
  private final Map<BlockPos, BlockEntity> blockEntities = new HashMap<>();
  private final List<Block> blocks = new ArrayList<>();
  private final Set<Class<?>> failedRenderers = new HashSet<>();
  public final int sizeX, sizeY, sizeZ;
  public int missingBlocks;
  private final RandomSource random = RandomSource.create(0);

  public StructureView(CompoundTag root) {
    var size =
        TemplateValidation.validate(
            root,
            new TemplateValidation.Budget(
                Limits.MAX_DIMENSION.get(), Limits.MAX_VOLUME.get(), Limits.MAX_BLOCKS.get()));
    sizeX = size.x();
    sizeY = size.y();
    sizeZ = size.z();
    var mc = Minecraft.getInstance();
    if (mc.level == null) throw new IllegalStateException("no_connection");
    var palette = root.getListOrEmpty("palette");
    if (palette.isEmpty()) palette = root.getListOrEmpty("palettes").getListOrEmpty(0);
    List<BlockState> decoded = new ArrayList<>();
    List<Boolean> missing = new ArrayList<>();
    var lookup =
        mc.level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BLOCK);
    for (int i = 0; i < palette.size(); i++) {
      var tag = palette.getCompoundOrEmpty(i);
      var id = net.minecraft.resources.Identifier.tryParse(tag.getStringOr("Name", ""));
      boolean absent =
          id == null || !net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(id);
      decoded.add(
          absent
              ? Blocks.MAGENTA_STAINED_GLASS.defaultBlockState()
              : NbtUtils.readBlockState(lookup, tag));
      missing.add(absent);
    }
    var blockTags = root.getListOrEmpty("blocks");
    for (int i = 0; i < blockTags.size(); i++) {
      var tag = blockTags.getCompoundOrEmpty(i);
      var p = tag.getListOrEmpty("pos");
      var pos = new BlockPos(p.getIntOr(0, 0), p.getIntOr(1, 0), p.getIntOr(2, 0));
      int index = tag.getIntOr("state", 0);
      var state = decoded.get(index);
      if (missing.get(index)) missingBlocks++;
      if (state.isAir()) continue;
      states.put(pos, state);
      blocks.add(new Block(pos, state));
      if (state.getBlock() instanceof EntityBlock entityBlock) {
        try {
          BlockEntity be =
              tag.contains("nbt")
                  ? BlockEntity.loadStatic(
                      pos, state, tag.getCompoundOrEmpty("nbt").copy(), mc.level.registryAccess())
                  : entityBlock.newBlockEntity(pos, state);
          if (be != null) {
            // Renderers receive a level for registry/light access, but never tick the preview
            // entity.
            be.setLevel(mc.level);
            blockEntities.put(pos, be);
          }
        } catch (RuntimeException e) {
          FTBQS.LOGGER.debug("Unsupported preview block entity at {}", pos, e);
        }
      }
    }
  }

  public void render(
      GuiGraphicsExtractor graphics,
      int x,
      int y,
      int w,
      int h,
      float yaw,
      float pitch,
      float zoom) {
    graphics.submitPictureInPictureRenderState(
        new StructurePreviewRenderer.State(
            new org.joml.Matrix3x2f(graphics.pose()),
            x,
            y,
            x + w,
            y + h,
            graphics.peekScissorStack(),
            this,
            yaw,
            pitch,
            zoom));
  }

  void renderScene(
      PoseStack pose,
      net.minecraft.client.renderer.MultiBufferSource.BufferSource buffer,
      int w,
      int h,
      float yaw,
      float pitch,
      float zoom) {
    var mc = Minecraft.getInstance();
    mc.gameRenderer.getLighting().setupFor(com.mojang.blaze3d.platform.Lighting.Entry.LEVEL);
    float diameter =
        (float) Math.sqrt((double) sizeX * sizeX + (double) sizeY * sizeY + (double) sizeZ * sizeZ);
    float scale = Math.min(w, h) * .86f / Math.max(1, diameter) * zoom;
    pose.pushPose();
    try {
      pose.scale(scale, -scale, -scale);
      pose.mulPose(Axis.XP.rotationDegrees(pitch));
      pose.mulPose(Axis.YP.rotationDegrees(yaw));
      pose.translate(-sizeX / 2f, -sizeY / 2f, -sizeZ / 2f);
      var renderer =
          new net.minecraft.client.renderer.block.ModelBlockRenderer(
              false, true, mc.getBlockColors());
      var fluidRenderer =
          new net.minecraft.client.renderer.block.FluidRenderer(
              mc.getModelManager().getFluidStateModelSet());
      for (var block : blocks) {
        try {
          if (block.state.getRenderShape() == RenderShape.MODEL) {
            var model = mc.getModelManager().getBlockStateModelSet().get(block.state);
            renderer.tesselateBlock(
                (ox, oy, oz, quad, instance) -> {
                  pose.pushPose();
                  try {
                    pose.translate(ox, oy, oz);
                    instance.setLightCoords(0xF000F0);
                    buffer
                        .getBuffer(
                            quad.materialInfo().layer().translucent()
                                ? net.minecraft.client.renderer.rendertype.RenderTypes
                                    .entityTranslucent(quad.materialInfo().sprite().atlasLocation())
                                : net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(
                                    quad.materialInfo().sprite().atlasLocation()))
                        .putBakedQuad(pose.last(), quad, instance);
                  } finally {
                    pose.popPose();
                  }
                },
                block.pos.getX(),
                block.pos.getY(),
                block.pos.getZ(),
                this,
                block.pos,
                block.state,
                model,
                block.state.getSeed(block.pos));
          }
          if (!block.state.getFluidState().isEmpty()) {
            pose.pushPose();
            try {
              pose.translate(
                  block.pos.getX() & ~15, block.pos.getY() & ~15, block.pos.getZ() & ~15);
              fluidRenderer.tesselate(
                  this,
                  block.pos,
                  layer ->
                      new TransformedConsumer(
                          buffer.getBuffer(
                              layer.translucent()
                                  ? net.minecraft.client.renderer.rendertype.RenderTypes
                                      .entityTranslucent(
                                          net.minecraft.client.renderer.texture.TextureAtlas
                                              .LOCATION_BLOCKS)
                                  : net.minecraft.client.renderer.rendertype.RenderTypes
                                      .entityCutout(
                                          net.minecraft.client.renderer.texture.TextureAtlas
                                              .LOCATION_BLOCKS)),
                          pose.last()),
                  block.state,
                  block.state.getFluidState());
            } finally {
              pose.popPose();
            }
          }
        } catch (RuntimeException e) {
          report(block.state.getBlock().getClass(), e);
        }
      }
      buffer.endBatch();
      var features = mc.gameRenderer.getFeatureRenderDispatcher();
      for (var be : blockEntities.values()) {
        if (failedRenderers.contains(be.getClass())) continue;
        pose.pushPose();
        try {
          pose.translate(be.getBlockPos().getX(), be.getBlockPos().getY(), be.getBlockPos().getZ());
          submitBlockEntity(be, pose, features.getSubmitNodeStorage());
        } catch (RuntimeException e) {
          report(be.getClass(), e);
        } finally {
          pose.popPose();
        }
      }
      features.renderAllFeatures();
    } finally {
      pose.popPose();
    }
  }

  private static <
          T extends BlockEntity,
          S extends net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState>
      void submitBlockEntity(
          T be, PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector queue) {
    net.minecraft.client.renderer.blockentity.BlockEntityRenderer<T, S> renderer =
        Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(be);
    if (renderer == null) return;
    S state = renderer.createRenderState();
    renderer.extractRenderState(
        be, state, 0, net.minecraft.world.phys.Vec3.atCenterOf(be.getBlockPos()), null);
    renderer.submit(
        state, pose, queue, new net.minecraft.client.renderer.state.level.CameraRenderState());
  }

  private void report(Class<?> type, RuntimeException error) {
    if (failedRenderers.add(type))
      FTBQS.LOGGER.warn("Static structure renderer cannot display {}", type.getName(), error);
  }

  @Override
  public BlockState getBlockState(BlockPos pos) {
    return states.getOrDefault(pos, Blocks.AIR.defaultBlockState());
  }

  @Override
  public FluidState getFluidState(BlockPos pos) {
    return getBlockState(pos).getFluidState();
  }

  @Override
  public BlockEntity getBlockEntity(BlockPos pos) {
    return blockEntities.get(pos);
  }

  @Override
  public int getHeight() {
    return sizeY;
  }

  @Override
  public int getMinY() {
    return 0;
  }

  @Override
  public net.minecraft.world.level.CardinalLighting cardinalLighting() {
    return net.minecraft.world.level.CardinalLighting.DEFAULT;
  }

  @Override
  public LevelLightEngine getLightEngine() {
    return Minecraft.getInstance().level.getLightEngine();
  }

  @Override
  public int getBrightness(LightLayer layer, BlockPos pos) {
    return 15;
  }

  @Override
  public int getRawBrightness(BlockPos pos, int subtract) {
    return 15;
  }

  @Override
  public int getBlockTint(BlockPos pos, ColorResolver resolver) {
    var mc = Minecraft.getInstance();
    return mc.level.getBlockTint(mc.player == null ? pos : mc.player.blockPosition(), resolver);
  }

  private record TransformedConsumer(VertexConsumer delegate, PoseStack.Pose pose)
      implements VertexConsumer {
    @Override
    public VertexConsumer setColor(int color) {
      delegate.setColor(color);
      return this;
    }

    @Override
    public VertexConsumer setLineWidth(float width) {
      delegate.setLineWidth(width);
      return this;
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
      delegate.addVertex(pose.pose(), x, y, z);
      return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
      delegate.setColor(r, g, b, a);
      return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
      delegate.setUv(u, v);
      return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
      delegate.setUv1(u, v);
      return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
      delegate.setUv2(u, v);
      return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
      delegate.setNormal(pose, x, y, z);
      return this;
    }
  }
}
