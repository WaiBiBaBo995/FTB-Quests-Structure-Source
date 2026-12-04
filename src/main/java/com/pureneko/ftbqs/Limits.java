// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Limits {
  public static final ForgeConfigSpec SPEC;
  public static final ForgeConfigSpec.IntValue MAX_DIMENSION,
      MAX_VOLUME,
      MAX_BLOCKS,
      MAX_BYTES,
      CACHE_ENTRIES;

  static {
    var b = new ForgeConfigSpec.Builder();
    b.comment(
            "Limits apply on both ends. Increase client and server limits together for larger"
                + " structures.")
        .push("structures");
    MAX_DIMENSION = b.defineInRange("maxDimension", 128, 1, 512);
    MAX_VOLUME = b.defineInRange("maxVolume", 262144, 1, 16777216);
    MAX_BLOCKS = b.defineInRange("maxBlocks", 65536, 1, 1048576);
    MAX_BYTES =
        b.comment("Maximum compressed NBT size. Network replies are split into bounded chunks.")
            .defineInRange("maxCompressedBytes", 2097152, 1024, 8388608);
    CACHE_ENTRIES = b.defineInRange("clientCacheEntries", 32, 1, 128);
    b.pop();
    SPEC = b.build();
  }

  private Limits() {}
}
