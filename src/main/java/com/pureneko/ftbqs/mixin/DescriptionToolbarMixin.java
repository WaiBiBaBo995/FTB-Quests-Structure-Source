// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.mixin;

import com.pureneko.ftbqs.client.widget.MediaToolbarButton;
import com.pureneko.ftbqs.media.MediaSpec;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.client.gui.widget.Widget;
import java.util.ArrayList;
import java.util.Comparator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
    targets = "dev.ftb.mods.ftbquests.client.gui.MultilineTextEditorScreen$ToolbarPanel",
    remap = false)
public abstract class DescriptionToolbarMixin {
  @Unique private MediaToolbarButton ftbqs$structureButton;
  @Unique private MediaToolbarButton ftbqs$ponderButton;

  @Inject(method = "addWidgets", at = @At("TAIL"))
  private void ftbqs$addActions(CallbackInfo ci) {
    var panel = (Panel) (Object) this;
    ftbqs$structureButton = new MediaToolbarButton(panel, MediaSpec.Kind.STRUCTURE);
    ftbqs$ponderButton = new MediaToolbarButton(panel, MediaSpec.Kind.PONDER);
    panel.add(ftbqs$structureButton);
    panel.add(ftbqs$ponderButton);
  }

  @Inject(method = "alignWidgets", at = @At("TAIL"))
  private void ftbqs$alignActions(CallbackInfo ci) {
    if (ftbqs$structureButton == null) return;
    var panel = (Panel) (Object) this;
    // Fixed FTB 2101.1.39 order: confirm, cancel, ... image, undo, JSON. Keep native layout,
    // insert two 16px actions immediately after image, and leave cancel pinned at the right.
    var cancel = panel.getWidgets().get(1);
    var image = panel.getWidgets().get(12);
    int start = image.posX + image.width;
    for (var widget : panel.getWidgets()) {
      if (widget != cancel && !(widget instanceof MediaToolbarButton) && widget.posX >= start)
        widget.setX(widget.posX + 32);
    }
    ftbqs$structureButton.setPosAndSize(start, image.posY, 16, 16);
    ftbqs$ponderButton.setPosAndSize(start + 16, image.posY, 16, 16);
    var ordered = new ArrayList<Widget>();
    for (var widget : panel.getWidgets()) if (widget != cancel) ordered.add(widget);
    ordered.sort(Comparator.comparingInt(Widget::getPosX));
    int last = ordered.stream().mapToInt(widget -> widget.posX + widget.width).max().orElse(0);
    if (last > cancel.posX - 2) {
      // On small GUI scales, collapse the original spacer gaps before shrinking any buttons.
      int stride = Math.min(16, Math.max(8, (cancel.posX - 3) / ordered.size()));
      for (int i = 0; i < ordered.size(); i++)
        ordered.get(i).setPosAndSize(1 + i * stride, 1, stride, 16);
    }
  }
}
