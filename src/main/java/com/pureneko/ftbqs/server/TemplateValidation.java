// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.server;

import net.minecraft.nbt.CompoundTag;

public final class TemplateValidation {
  public record Budget(int dimension, int volume, int blocks) {}

  public record Size(int x, int y, int z, int blocks) {}

  public static Size validate(CompoundTag root, Budget budget) {
    var size = root.getListOrEmpty("size");
    if (size.size() != 3) throw new IllegalArgumentException("invalid_size");
    int x = size.getIntOr(0, 0), y = size.getIntOr(1, 0), z = size.getIntOr(2, 0);
    if (x < 1 || y < 1 || z < 1) throw new IllegalArgumentException("invalid_size");
    if (Math.max(x, Math.max(y, z)) > budget.dimension() || (long) x * y * z > budget.volume())
      throw new IllegalArgumentException("volume_limit");
    var blocks = root.getListOrEmpty("blocks");
    if (blocks.size() > budget.blocks()) throw new IllegalArgumentException("block_limit");
    var palette = root.getListOrEmpty("palette");
    if (palette.isEmpty()) {
      var palettes = root.getListOrEmpty("palettes");
      if (!palettes.isEmpty()) palette = palettes.getListOrEmpty(0);
    }
    if (palette.isEmpty() && !blocks.isEmpty())
      throw new IllegalArgumentException("invalid_palette");
    for (int i = 0; i < blocks.size(); i++) {
      var block = blocks.getCompoundOrEmpty(i);
      var pos = block.getListOrEmpty("pos");
      if (pos.size() != 3
          || pos.getIntOr(0, 0) < 0
          || pos.getIntOr(0, 0) >= x
          || pos.getIntOr(1, 0) < 0
          || pos.getIntOr(1, 0) >= y
          || pos.getIntOr(2, 0) < 0
          || pos.getIntOr(2, 0) >= z
          || block.getIntOr("state", 0) < 0
          || block.getIntOr("state", 0) >= palette.size())
        throw new IllegalArgumentException("invalid_block");
    }
    return new Size(x, y, z, blocks.size());
  }

  private TemplateValidation() {}
}
