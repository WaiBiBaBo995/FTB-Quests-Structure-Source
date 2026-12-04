// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.mixin;

import com.pureneko.ftbqs.client.MediaActions;
import com.pureneko.ftbqs.client.widget.MediaChapterImageButton;
import com.pureneko.ftbqs.media.MediaIcon;
import com.pureneko.ftbqs.media.MediaSpec;
import dev.ftb.mods.ftblibrary.client.gui.widget.ContextMenuItem;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftbquests.client.gui.quests.ChapterImageButton;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestPanel;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestScreen;
import dev.ftb.mods.ftbquests.quest.ChapterImage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = QuestPanel.class, remap = false)
public abstract class QuestPanelMixin {
  @Shadow @Final private QuestScreen questScreen;
  @Shadow protected double questX;
  @Shadow protected double questY;

  @Redirect(
      method = "lambda$addWidgets$1",
      at =
          @At(
              value = "NEW",
              target = "dev/ftb/mods/ftbquests/client/gui/quests/ChapterImageButton"))
  private ChapterImageButton ftbqs$widget(Panel panel, ChapterImage image) {
    return image.getImage() instanceof MediaIcon
        ? new MediaChapterImageButton(panel, image)
        : new ChapterImageButton(panel, image);
  }

  @ModifyArg(
      method = "mousePressed",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Ldev/ftb/mods/ftbquests/client/gui/quests/QuestScreen;openContextMenu(Ljava/util/List;)Ldev/ftb/mods/ftblibrary/client/gui/widget/ContextMenu;"),
      index = 0)
  private List<ContextMenuItem> ftbqs$menu(List<ContextMenuItem> original) {
    var menu = new ArrayList<>(original);
    double x = questX, y = questY;
    menu.add(
        new ContextMenuItem(
            Component.translatable("ftbqs.add_structure"),
            Icons.ART,
            b -> MediaActions.createCanvas(questScreen, x, y, MediaSpec.Kind.STRUCTURE)));
    menu.add(
        new ContextMenuItem(
            Component.translatable("ftbqs.add_ponder"),
            Icons.ART,
            b -> MediaActions.createCanvas(questScreen, x, y, MediaSpec.Kind.PONDER)));
    return menu;
  }
}
