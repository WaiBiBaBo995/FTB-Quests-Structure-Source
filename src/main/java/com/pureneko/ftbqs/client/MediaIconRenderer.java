// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.pureneko.ftbqs.media.MediaIcon;
import dev.ftb.mods.ftblibrary.client.icon.IconRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class MediaIconRenderer implements IconRenderer<MediaIcon> {
  public static final MediaIconRenderer INSTANCE = new MediaIconRenderer();

  public void render(MediaIcon icon, GuiGraphicsExtractor g, int x, int y, int w, int h) {
    g.fill(x, y, x + w, y + h, 0xff263c45);
    if (w >= 8 && h >= 8) g.fill(x + w / 4, y + h / 4, x + 3 * w / 4, y + 3 * h / 4, 0xff80dbc3);
  }

  public double aspectRatio(MediaIcon icon) {
    return icon.spec().width() / (double) icon.spec().height();
  }

  public boolean isAspectRatioKnown() {
    return true;
  }
}
