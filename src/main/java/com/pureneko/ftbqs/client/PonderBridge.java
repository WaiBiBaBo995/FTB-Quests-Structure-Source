// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.pureneko.ftbqs.media.MediaSpec;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Only this interface crosses the optional-mod boundary. */
public interface PonderBridge {
  record Choice(ResourceLocation id, String title) {}

  interface Scene {
    void render(
        GuiGraphics graphics, int x, int y, int w, int h, int mx, int my, float partialTick);

    void tick();

    void play();

    boolean finished();

    void openNative();

    default void close() {}
  }

  List<Choice> components();

  List<Choice> scenes(ResourceLocation component);

  Scene create(MediaSpec spec);

  boolean keyDown();

  String keyName();
}
