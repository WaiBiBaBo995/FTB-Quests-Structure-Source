// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs;

import static org.junit.jupiter.api.Assertions.*;

import com.pureneko.ftbqs.server.TemplateValidation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

class TemplateValidationTest {
  private static final TemplateValidation.Budget BUDGET =
      new TemplateValidation.Budget(128, 262144, 65536);

  private CompoundTag template(int x, int y, int z) {
    var root = new CompoundTag();
    var size = new ListTag();
    for (int value : new int[] {x, y, z}) size.add(IntTag.valueOf(value));
    root.put("size", size);
    var palette = new ListTag();
    var state = new CompoundTag();
    state.putString("Name", "minecraft:stone");
    palette.add(state);
    root.put("palette", palette);
    var blocks = new ListTag();
    var block = new CompoundTag();
    var pos = new ListTag();
    for (int i = 0; i < 3; i++) pos.add(IntTag.valueOf(0));
    block.put("pos", pos);
    block.putInt("state", 0);
    blocks.add(block);
    root.put("blocks", blocks);
    return root;
  }

  @Test
  void acceptsValidTemplate() {
    assertEquals(1, TemplateValidation.validate(template(7, 6, 7), BUDGET).blocks());
  }

  @Test
  void rejectsOversizedVolumeWithoutOverflow() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            TemplateValidation.validate(
                template(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE), BUDGET));
    assertThrows(
        IllegalArgumentException.class,
        () -> TemplateValidation.validate(template(128, 128, 128), BUDGET));
  }

  @Test
  void rejectsBadPaletteReferencesAndCoordinates() {
    var root = template(1, 1, 1);
    root.getListOrEmpty("blocks").getCompoundOrEmpty(0).putInt("state", 100);
    assertThrows(IllegalArgumentException.class, () -> TemplateValidation.validate(root, BUDGET));
    var other = template(1, 1, 1);
    other
        .getListOrEmpty("blocks")
        .getCompoundOrEmpty(0)
        .getListOrEmpty("pos")
        .set(1, IntTag.valueOf(1));
    assertThrows(IllegalArgumentException.class, () -> TemplateValidation.validate(other, BUDGET));
  }
}
