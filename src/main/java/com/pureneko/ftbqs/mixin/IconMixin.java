// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.mixin;

import com.pureneko.ftbqs.media.MediaIcon;
import com.pureneko.ftbqs.media.MediaSpec;
import dev.ftb.mods.ftblibrary.icon.Icon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Icon.class, remap = false)
public abstract class IconMixin {
  @Inject(method = "getIconInternal", at = @At("HEAD"), cancellable = true)
  private static void ftbqs$parse(String value, CallbackInfoReturnable<Icon> cir) {
    if (value.startsWith(MediaSpec.PREFIX)) {
      cir.setReturnValue(MediaSpec.parse(value).<Icon>map(MediaIcon::new).orElseGet(Icon::empty));
    }
  }
}
