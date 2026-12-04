// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.media;

import dev.ftb.mods.ftblibrary.client.icon.IconRenderer;
import dev.ftb.mods.ftblibrary.icon.Icon;

public final class MediaIcon extends Icon<MediaIcon> {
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
  public IconRenderer<MediaIcon> getRenderer() {
    return com.pureneko.ftbqs.client.MediaIconRenderer.INSTANCE;
  }
}
