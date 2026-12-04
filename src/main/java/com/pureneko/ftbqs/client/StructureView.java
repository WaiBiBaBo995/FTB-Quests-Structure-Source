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
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.client.model.data.ModelData;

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
    var palette = root.getList("palette", Tag.TAG_COMPOUND);
    if (palette.isEmpty()) palette = root.getList("palettes", Tag.TAG_LIST).getList(0);
    List<BlockState> decoded = new ArrayList<>();
    List<Boolean> missing = new ArrayList<>();
    var lookup = mc.level.holderLookup(net.minecraft.core.registries.Registries.BLOCK);
    for (int i = 0; i < palette.size(); i++) {
      var tag = palette.getCompound(i);
      var id = net.minecraft.resources.ResourceLocation.tryParse(tag.getString("Name"));
      boolean absent =
          id == null || !net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(id);
      decoded.add(
          absent
              ? Blocks.MAGENTA_STAINED_GLASS.defaultBlockState()
              : NbtUtils.readBlockState(lookup, tag));
      missing.add(absent);
    }
    var blockTags = root.getList("blocks", Tag.TAG_COMPOUND);
    for (int i = 0; i < blockTags.size(); i++) {
      var tag = blockTags.getCompound(i);
      var p = tag.getList("pos", Tag.TAG_INT);
      var pos = new BlockPos(p.getInt(0), p.getInt(1), p.getInt(2));
      int index = tag.getInt("state");
      var state = decoded.get(index);
      if (missing.get(index)) missingBlocks++;
      if (state.isAir()) continue;
      states.put(pos, state);
      blocks.add(new Block(pos, state));
      if (state.getBlock() instanceof EntityBlock entityBlock) {
        try {
          BlockEntity be =
              tag.contains("nbt", Tag.TAG_COMPOUND)
                  ? BlockEntity.loadStatic(pos, state, tag.getCompound("nbt").copy())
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
      GuiGraphics graphics, int x, int y, int w, int h, float yaw, float pitch, float zoom) {
    var mc = Minecraft.getInstance();
    var dispatcher = mc.getBlockRenderer();
    var buffer = mc.renderBuffers().bufferSource();
    PoseStack pose = graphics.pose();
    float diameter =
        (float) Math.sqrt((double) sizeX * sizeX + (double) sizeY * sizeY + (double) sizeZ * sizeZ);
    float scale = Math.min(w, h) * .86f / Math.max(1, diameter) * zoom;
    pose.pushPose();
    try {
      pose.translate(x + w / 2f, y + h / 2f, 250);
      pose.scale(scale, -scale, scale);
      pose.mulPose(Axis.XP.rotationDegrees(pitch));
      pose.mulPose(Axis.YP.rotationDegrees(yaw));
      pose.translate(-sizeX / 2f, -sizeY / 2f, -sizeZ / 2f);
      for (Block block : blocks) {
        if (block.state.getRenderShape() != RenderShape.MODEL) continue;
        pose.pushPose();
        try {
          pose.translate(block.pos.getX(), block.pos.getY(), block.pos.getZ());
          var model = dispatcher.getBlockModel(block.state);
          random.setSeed(block.state.getSeed(block.pos));
          for (var type : model.getRenderTypes(block.state, random, ModelData.EMPTY)) {
            dispatcher.renderBatched(
                block.state,
                block.pos,
                this,
                pose,
                buffer.getBuffer(type),
                true,
                random,
                ModelData.EMPTY,
                type);
          }
        } catch (RuntimeException e) {
          report(block.state.getBlock().getClass(), e);
        } finally {
          pose.popPose();
        }
      }
      for (Block block : blocks) {
        FluidState fluid = block.state.getFluidState();
        if (fluid.isEmpty()) continue;
        pose.pushPose();
        try {
          // Vanilla fluid tessellation emits chunk-local coordinates.
          pose.translate(block.pos.getX() & ~15, block.pos.getY() & ~15, block.pos.getZ() & ~15);
          var consumer =
              new TransformedConsumer(
                  buffer.getBuffer(ItemBlockRenderTypes.getRenderLayer(fluid)), pose.last());
          dispatcher.renderLiquid(block.pos, this, consumer, block.state, fluid);
        } catch (RuntimeException e) {
          report(fluid.getType().getClass(), e);
        } finally {
          pose.popPose();
        }
      }
      for (var entry : blockEntities.entrySet()) {
        var be = entry.getValue();
        if (failedRenderers.contains(be.getClass())) continue;
        pose.pushPose();
        try {
          var pos = entry.getKey();
          pose.translate(pos.getX(), pos.getY(), pos.getZ());
          renderBlockEntity(be, pose, buffer);
        } catch (RuntimeException e) {
          report(be.getClass(), e);
        } finally {
          pose.popPose();
        }
      }
      buffer.endBatch();
    } finally {
      pose.popPose();
    }
  }

  private static <T extends BlockEntity> void renderBlockEntity(
      T be, PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffer) {
    BlockEntityRenderer<T> renderer =
        Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(be);
    if (renderer != null)
      renderer.render(be, 0, pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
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
  public int getMinBuildHeight() {
    return 0;
  }

  @Override
  public float getShade(Direction direction, boolean shade) {
    if (!shade) return 1;
    return switch (direction) {
      case DOWN -> .5f;
      case UP -> 1;
      case NORTH, SOUTH -> .8f;
      case EAST, WEST -> .65f;
    };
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
    public void endVertex() {
      delegate.endVertex();
    }

    @Override
    public void defaultColor(int r, int g, int b, int a) {
      delegate.defaultColor(r, g, b, a);
    }

    @Override
    public void unsetDefaultColor() {
      delegate.unsetDefaultColor();
    }

    @Override
    public VertexConsumer vertex(double x, double y, double z) {
      delegate.vertex(pose.pose(), (float) x, (float) y, (float) z);
      return this;
    }

    @Override
    public VertexConsumer color(int r, int g, int b, int a) {
      delegate.color(r, g, b, a);
      return this;
    }

    @Override
    public VertexConsumer uv(float u, float v) {
      delegate.uv(u, v);
      return this;
    }

    @Override
    public VertexConsumer overlayCoords(int u, int v) {
      delegate.overlayCoords(u, v);
      return this;
    }

    @Override
    public VertexConsumer uv2(int u, int v) {
      delegate.uv2(u, v);
      return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z) {
      delegate.normal(pose.normal(), x, y, z);
      return this;
    }
  }
}
