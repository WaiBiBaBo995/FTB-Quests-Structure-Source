// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

/** Some Forge Ponder artifacts list only the platform mixins in their manifest. */
public final class ForgeMixinPlugin implements IMixinConfigPlugin {
  @Override
  public void onLoad(String mixinPackage) {
    String config = "ponder-common.mixins.json";
    try (var resource = MixinService.getService().getResourceAsStream(config)) {
      if (resource != null
          && Mixins.getConfigs().stream().noneMatch(c -> c.getName().equals(config))) {
        Mixins.addConfiguration(config);
      }
    } catch (java.io.IOException exception) {
      throw new IllegalStateException(
          "Cannot inspect optional Ponder mixin configuration", exception);
    }
  }

  @Override
  public String getRefMapperConfig() {
    return null;
  }

  @Override
  public boolean shouldApplyMixin(String target, String mixin) {
    return true;
  }

  @Override
  public void acceptTargets(Set<String> ours, Set<String> others) {}

  @Override
  public List<String> getMixins() {
    return null;
  }

  @Override
  public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}

  @Override
  public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
