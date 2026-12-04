// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.media;

import dev.ftb.mods.ftblibrary.icon.Icon;
import net.minecraft.client.gui.GuiGraphics;

/** No Ponder or client initialization here: FTB also deserializes icons on dedicated servers. */
public final class MediaIcon extends Icon {
  private final MediaSpec spec;

  public MediaIcon(MediaSpec spec) {
    this.spec = spec;
  }

  public MediaSpec spec() {
    return spec;
  }

  @Override
  public String toString() {
    return spec.encode();
  }

  @Override
  public double aspectRatio() {
    return spec.width() / (double) spec.height();
  }

  @Override
  public void draw(GuiGraphics graphics, int x, int y, int w, int h) {
    // Full previews are widget-owned; thumbnails must never compile scenes or send network traffic.
    graphics.fill(x, y, x + w, y + h, 0xff263c45);
    if (w >= 8 && h >= 8)
      graphics.fill(x + w / 4, y + h / 4, x + 3 * w / 4, y + 3 * h / 4, 0xff80dbc3);
  }
}
