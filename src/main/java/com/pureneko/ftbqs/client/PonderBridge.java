// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.pureneko.ftbqs.media.MediaSpec;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Only this interface crosses the optional-mod boundary. */
public interface PonderBridge {
  record Choice(Identifier id, String title) {}

  interface Scene {
    void render(
        GuiGraphicsExtractor graphics,
        int x,
        int y,
        int w,
        int h,
        int mx,
        int my,
        float partialTick);

    void tick();

    void play();

    boolean finished();

    void openNative();

    default void close() {}
  }

  List<Choice> components();

  List<Choice> scenes(Identifier component);

  Scene create(MediaSpec spec);

  boolean keyDown();

  String keyName();
}
