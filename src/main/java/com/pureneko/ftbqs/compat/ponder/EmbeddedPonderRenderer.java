// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.compat.ponder;

import com.mojang.blaze3d.vertex.PoseStack;
import net.createmod.ponder.api.client.scene.PonderScene;
import net.createmod.ponder.impl.client.gui.*;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.WindowRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.joml.Matrix3x2f;

public final class EmbeddedPonderRenderer
    extends PictureInPictureRenderer<EmbeddedPonderRenderer.State> {
  public record State(
      Matrix3x2f pose, ScreenRectangle scissorArea, PonderScene scene, float partial)
      implements PictureInPictureRenderState {
    public int x0() {
      return 0;
    }

    public int y0() {
      return 0;
    }

    public int x1() {
      return 480;
    }

    public int y1() {
      return 320;
    }

    public float scale() {
      return 1;
    }

    public ScreenRectangle bounds() {
      var b = new ScreenRectangle(0, 0, 480, 320).transformMaxBounds(pose);
      return scissorArea == null ? b : b.intersection(scissorArea);
    }
  }

  private final NativeRenderer renderer;

  public EmbeddedPonderRenderer(MultiBufferSource.BufferSource buffers) {
    super(buffers);
    renderer = new NativeRenderer(buffers);
  }

  public Class<State> getRenderStateClass() {
    return State.class;
  }

  protected String getTextureLabel() {
    return "ftbqs ponder";
  }

  protected void renderToTexture(State s, PoseStack pose) {
    WindowRenderState window = new WindowRenderState();
    window.guiScale = (int) net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScale();
    window.width = 480 * window.guiScale;
    window.height = 320 * window.guiScale;
    renderer.draw(
        new PonderSceneRenderState(
            new Matrix3x2f(),
            s.scene(),
            480,
            320,
            0,
            net.createmod.catnip.api.animation.LerpedFloat.linear().startWithValue(0),
            s.partial(),
            window),
        pose);
  }

  @Override
  public void close() {
    super.close();
    renderer.close();
  }

  private static final class NativeRenderer extends PonderSceneRenderer {
    NativeRenderer(MultiBufferSource.BufferSource b) {
      super(b);
    }

    void draw(PonderSceneRenderState state, PoseStack pose) {
      super.renderToTexture(state, pose);
    }
  }
}
