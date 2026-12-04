// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.joml.Matrix3x2f;

public final class StructurePreviewRenderer
    extends PictureInPictureRenderer<StructurePreviewRenderer.State> {
  public record State(
      Matrix3x2f pose,
      int x0,
      int y0,
      int x1,
      int y1,
      ScreenRectangle scissorArea,
      StructureView view,
      float yaw,
      float pitch,
      float zoom)
      implements PictureInPictureRenderState {
    public float scale() {
      return 1;
    }

    public ScreenRectangle bounds() {
      var b = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(pose);
      return scissorArea == null ? b : b.intersection(scissorArea);
    }
  }

  public StructurePreviewRenderer(MultiBufferSource.BufferSource buffers) {
    super(buffers);
  }

  public Class<State> getRenderStateClass() {
    return State.class;
  }

  protected float getTranslateY(int height, int guiScale) {
    return height / 2f;
  }

  protected String getTextureLabel() {
    return "ftbqs structure";
  }

  protected void renderToTexture(State state, PoseStack pose) {
    state
        .view()
        .renderScene(
            pose,
            bufferSource,
            state.x1() - state.x0(),
            state.y1() - state.y0(),
            state.yaw(),
            state.pitch(),
            state.zoom());
  }
}
