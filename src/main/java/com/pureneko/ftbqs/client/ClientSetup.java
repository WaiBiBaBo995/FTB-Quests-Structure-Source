// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.pureneko.ftbqs.FTBQS;
import com.pureneko.ftbqs.compat.ponder.PonderCompat;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = FTBQS.ID, dist = Dist.CLIENT)
public final class ClientSetup {
  public static PonderBridge ponder;

  public ClientSetup(IEventBus bus) {
    bus.addListener(this::setup);
    bus.addListener(this::reloadListeners);
    bus.addListener(
        (net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent e) -> {
          e.register(StructurePreviewRenderer.State.class, StructurePreviewRenderer::new);
          if (ModList.get().isLoaded("ponder")) PonderRenderers.register(e);
        });
    NeoForge.EVENT_BUS.addListener(this::logout);
  }

  private void setup(FMLClientSetupEvent event) {
    event.enqueueWork(
        () -> {
          if (ModList.get().isLoaded("ponder")) ponder = new PonderCompat();
        });
  }

  private void reloadListeners(AddClientReloadListenersEvent event) {
    event.addListener(
        net.minecraft.resources.Identifier.fromNamespaceAndPath("ftbqs", "templates"),
        (ResourceManagerReloadListener) manager -> ClientTemplates.resourceReload());
  }

  private void logout(ClientPlayerNetworkEvent.LoggingOut event) {
    ClientTemplates.clear();
  }
}
