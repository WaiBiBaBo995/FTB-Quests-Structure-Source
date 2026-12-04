// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.pureneko.ftbqs.FTBQS;
import com.pureneko.ftbqs.compat.ponder.PonderCompat;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = FTBQS.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
  public static PonderBridge ponder;

  @SubscribeEvent
  public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
    event.enqueueWork(
        () -> {
          if (net.minecraftforge.fml.ModList.get().isLoaded("ponder")) ponder = new PonderCompat();
        });
    net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
        (net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) ->
            ClientTemplates.clear());
  }

  @SubscribeEvent
  public static void reload(
      net.minecraftforge.client.event.RegisterClientReloadListenersEvent event) {
    event.registerReloadListener(
        (net.minecraft.server.packs.resources.ResourceManagerReloadListener)
            manager -> ClientTemplates.resourceReload());
  }
}
