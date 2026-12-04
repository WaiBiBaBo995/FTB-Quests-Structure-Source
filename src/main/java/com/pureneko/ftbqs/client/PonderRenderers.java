// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

public final class PonderRenderers {
  public static void register(
      net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent event) {
    event.register(
        com.pureneko.ftbqs.compat.ponder.EmbeddedPonderRenderer.State.class,
        com.pureneko.ftbqs.compat.ponder.EmbeddedPonderRenderer::new);
  }
}
