// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs;

import com.mojang.logging.LogUtils;
import com.pureneko.ftbqs.network.MediaNetwork;
import com.pureneko.ftbqs.server.StructureService;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

@Mod(FTBQS.ID)
public final class FTBQS {
  public static final String ID = "ftbqs";
  public static final Logger LOGGER = LogUtils.getLogger();

  public FTBQS() {
    net.minecraftforge.fml.ModLoadingContext.get()
        .registerConfig(net.minecraftforge.fml.config.ModConfig.Type.COMMON, Limits.SPEC);
    MediaNetwork.register();
    net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
        StructureService::onDatapackSync);
    net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
        StructureService::onServerStopped);
  }
}
