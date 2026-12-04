// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Catnip 1.0.52's initial config sync calls set(), which requires a non-null initial value. */
@Pseudo
@Mixin(targets = "net.createmod.catnip.api.config.definition.ConfigValue", remap = false)
public abstract class CatnipConfigValueMixin {
  @Shadow @Final public Object defaultValue;
  @Shadow private Object value;

  @Inject(method = "<init>", at = @At("TAIL"))
  private void ftbqs$initializeDefault(CallbackInfo ci) {
    if (value == null) value = defaultValue;
  }
}
