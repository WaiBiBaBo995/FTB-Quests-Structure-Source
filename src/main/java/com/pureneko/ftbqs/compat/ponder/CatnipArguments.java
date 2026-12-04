// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.compat.ponder;

import com.mojang.brigadier.arguments.ArgumentType;
import java.util.function.Supplier;
import net.createmod.catnip.impl.command.argument.ConfigIdArgument;
import net.createmod.catnip.impl.command.argument.ConfigPathArgument;
import net.createmod.catnip.impl.command.argument.ModIdArgument;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Catnip 1.0.52 leaves these wire serializers unregistered, preventing player login. */
public final class CatnipArguments {
  public static void register(RegisterEvent event) {
    if (!event.getRegistryKey().equals(Registries.COMMAND_ARGUMENT_TYPE)) return;
    register(event, "catnip_mod_id", ModIdArgument.class, ModIdArgument::modId);
    register(event, "catnip_config_id", ConfigIdArgument.class, ConfigIdArgument::configId);
    register(event, "catnip_config_path", ConfigPathArgument.class, ConfigPathArgument::path);
  }

  private static <T extends ArgumentType<?>> void register(
      RegisterEvent event, String name, Class<T> type, Supplier<T> factory) {
    // Later Catnip versions can supply their own registration without a duplicate mapping.
    if (!ArgumentTypeInfos.isClassRecognized(type)) {
      event.register(
          Registries.COMMAND_ARGUMENT_TYPE,
          Identifier.fromNamespaceAndPath("ftbqs", name),
          () ->
              ArgumentTypeInfos.registerByClass(type, SingletonArgumentInfo.contextFree(factory)));
    }
  }

  private CatnipArguments() {}
}
