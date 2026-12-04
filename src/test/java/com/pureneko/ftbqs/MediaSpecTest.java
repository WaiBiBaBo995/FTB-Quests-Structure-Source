// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs;

import static org.junit.jupiter.api.Assertions.*;

import com.pureneko.ftbqs.media.MediaSpec;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class MediaSpecTest {
  @Test
  void preservesUnicodeAndPunctuationAcrossFtbIconSerialization() {
    var spec =
        new MediaSpec(
            MediaSpec.Kind.STRUCTURE,
            ResourceLocation.parse("pack:buildings/a"),
            null,
            "标题 ; + & ? 空格",
            -45,
            25,
            1.2f,
            0x80404040,
            240,
            180);
    assertEquals(spec, MediaSpec.parse(spec.encode()).orElseThrow());
    assertFalse(spec.encode().contains("; "));
    assertFalse(spec.encode().contains(" + "));
    assertEquals(spec.title(), MediaSpec.parse(spec.readable()).orElseThrow().title());
    assertFalse(
        spec.descriptionTag().contains("&"),
        "FTB parses ampersands as formatting before image tags");
    assertFalse(spec.readable().contains("&"));
  }

  @Test
  void understandsHandWrittenPonderTags() {
    var spec =
        MediaSpec.parse("ftbqs:ponder/create:shaft?scene=create:shaft;title=Hello%20world;zoom=2")
            .orElseThrow();
    assertEquals(MediaSpec.Kind.PONDER, spec.kind());
    assertEquals(ResourceLocation.parse("create:shaft"), spec.scene());
    assertEquals("Hello world", spec.title());
    assertEquals(2f, spec.zoom());
  }

  @Test
  void rejectsCorruptAndUnboundedSpecs() {
    assertTrue(MediaSpec.parse("ftbqs:v1:bad base64").isEmpty());
    assertTrue(MediaSpec.parse("ftbqs:structure/pack:a?zoom=NaN").isEmpty());
    assertTrue(MediaSpec.parse("ftbqs:structure/pack:a?pitch=Infinity").isEmpty());
    assertTrue(MediaSpec.parse("x".repeat(13000)).isEmpty());
    assertTrue(MediaSpec.parse("minecraft:stone").isEmpty());
  }
}
