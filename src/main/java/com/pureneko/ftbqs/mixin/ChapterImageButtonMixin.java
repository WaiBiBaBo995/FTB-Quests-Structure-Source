// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.mixin;

import com.pureneko.ftbqs.client.MediaActions;
import com.pureneko.ftbqs.media.MediaIcon;
import dev.ftb.mods.ftblibrary.client.gui.widget.ContextMenuItem;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftbquests.client.gui.quests.ChapterImageButton;
import dev.ftb.mods.ftbquests.quest.ChapterImage;
import dev.ftb.mods.ftbquests.quest.ImageClickAction;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ChapterImageButton.class, remap = false)
public abstract class ChapterImageButtonMixin {
  @Shadow @Final private ChapterImage chapterImage;

  @Redirect(
      method = "checkMouseOver",
      at =
          @At(
              value = "INVOKE",
              target = "Ldev/ftb/mods/ftbquests/quest/ImageClickAction;isNone()Z"))
  private boolean ftbqs$allowHover(ImageClickAction action) {
    return !(chapterImage.getImage() instanceof MediaIcon) && action.isNone();
  }

  @ModifyArg(
      method = "onClicked",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Ldev/ftb/mods/ftblibrary/client/gui/widget/BaseScreen;openContextMenu(Ljava/util/List;)Ldev/ftb/mods/ftblibrary/client/gui/widget/ContextMenu;"),
      index = 0)
  private List<ContextMenuItem> ftbqs$edit(List<ContextMenuItem> original) {
    if (!(chapterImage.getImage() instanceof MediaIcon)) return original;
    var menu = new ArrayList<>(original);
    menu.set(
        2,
        new ContextMenuItem(
            Component.translatable("selectServer.edit"),
            Icons.SETTINGS,
            b -> MediaActions.editCanvas(chapterImage)));
    return menu;
  }
}
