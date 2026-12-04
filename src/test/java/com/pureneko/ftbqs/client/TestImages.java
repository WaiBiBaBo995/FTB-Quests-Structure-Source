// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import dev.ftb.mods.ftblibrary.util.client.ImageComponent;
import net.minecraft.network.chat.Component;

final class TestImages {
  static ImageComponent find(Component component) {
    if (component.getContents() instanceof ImageComponent image) return image;
    for (Component child : component.getSiblings()) {
      ImageComponent image = find(child);
      if (image != null) return image;
    }
    return null;
  }
}
