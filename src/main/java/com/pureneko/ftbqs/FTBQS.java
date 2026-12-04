// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs;

import com.mojang.logging.LogUtils;
import com.pureneko.ftbqs.network.MediaNetwork;
import com.pureneko.ftbqs.server.StructureService;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(FTBQS.ID)
public final class FTBQS {
  public static final String ID = "ftbqs";
  public static final Logger LOGGER = LogUtils.getLogger();

  public FTBQS(IEventBus bus, ModContainer container) {
    container.registerConfig(ModConfig.Type.COMMON, Limits.SPEC);
    bus.addListener(MediaNetwork::register);
    if (net.neoforged.fml.ModList.get().isLoaded("catnip")) {
      bus.addListener(com.pureneko.ftbqs.compat.ponder.CatnipArguments::register);
    }
    NeoForge.EVENT_BUS.addListener(StructureService::onDatapackSync);
    NeoForge.EVENT_BUS.addListener(StructureService::onServerStopped);
  }
}
