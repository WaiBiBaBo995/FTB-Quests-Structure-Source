// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

public final class TemplateValidation {
  public record Budget(int dimension, int volume, int blocks) {}

  public record Size(int x, int y, int z, int blocks) {}

  public static Size validate(CompoundTag root, Budget budget) {
    var size = root.getList("size", Tag.TAG_INT);
    if (size.size() != 3) throw new IllegalArgumentException("invalid_size");
    int x = size.getInt(0), y = size.getInt(1), z = size.getInt(2);
    if (x < 1 || y < 1 || z < 1) throw new IllegalArgumentException("invalid_size");
    if (Math.max(x, Math.max(y, z)) > budget.dimension() || (long) x * y * z > budget.volume())
      throw new IllegalArgumentException("volume_limit");
    var blocks = root.getList("blocks", Tag.TAG_COMPOUND);
    if (blocks.size() > budget.blocks()) throw new IllegalArgumentException("block_limit");
    var palette = root.getList("palette", Tag.TAG_COMPOUND);
    if (palette.isEmpty()) {
      var palettes = root.getList("palettes", Tag.TAG_LIST);
      if (!palettes.isEmpty()) palette = palettes.getList(0);
    }
    if (palette.isEmpty() && !blocks.isEmpty())
      throw new IllegalArgumentException("invalid_palette");
    for (int i = 0; i < blocks.size(); i++) {
      var block = blocks.getCompound(i);
      var pos = block.getList("pos", Tag.TAG_INT);
      if (pos.size() != 3
          || pos.getInt(0) < 0
          || pos.getInt(0) >= x
          || pos.getInt(1) < 0
          || pos.getInt(1) >= y
          || pos.getInt(2) < 0
          || pos.getInt(2) >= z
          || block.getInt("state") < 0
          || block.getInt("state") >= palette.size())
        throw new IllegalArgumentException("invalid_block");
    }
    return new Size(x, y, z, blocks.size());
  }

  private TemplateValidation() {}
}
