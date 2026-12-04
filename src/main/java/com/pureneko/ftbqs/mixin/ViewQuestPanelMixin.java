// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.mixin;

import com.pureneko.ftbqs.client.MediaActions;
import com.pureneko.ftbqs.client.widget.MediaDescriptionWidget;
import com.pureneko.ftbqs.media.MediaIcon;
import com.pureneko.ftbqs.media.MediaSpec;
import dev.ftb.mods.ftblibrary.client.gui.widget.ContextMenuItem;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.client.util.ImageComponent;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftbquests.client.gui.ImageComponentWidget;
import dev.ftb.mods.ftbquests.client.gui.quests.ViewQuestPanel;
import dev.ftb.mods.ftbquests.quest.translation.TranslationKey;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ViewQuestPanel.class, remap = false)
public abstract class ViewQuestPanelMixin {
  @Invoker("getCurrentPage")
  protected abstract int ftbqs$page();

  @Invoker("appendToPage")
  protected abstract void ftbqs$append(List<String> lines, List<String> addition, int page);

  @Redirect(
      method = "addDescriptionText",
      at = @At(value = "NEW", target = "dev/ftb/mods/ftbquests/client/gui/ImageComponentWidget"))
  private ImageComponentWidget ftbqs$widget(
      ViewQuestPanel view, Panel parent, ImageComponent component, int index) {
    return component.getImage() instanceof MediaIcon
        ? new MediaDescriptionWidget(view, parent, component, index)
        : new ImageComponentWidget(view, parent, component, index);
  }

  @ModifyArg(
      method = "openEditButtonContextMenu",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Ldev/ftb/mods/ftblibrary/client/gui/widget/BaseScreen;openContextMenu(Ljava/util/List;)Ldev/ftb/mods/ftblibrary/client/gui/widget/ContextMenu;"),
      index = 0)
  private List<ContextMenuItem> ftbqs$menu(List<ContextMenuItem> original) {
    var menu = new ArrayList<>(original);
    menu.add(
        new ContextMenuItem(
            Component.translatable("ftbqs.add_structure"),
            Icons.ART,
            b -> ftbqs$create(MediaSpec.Kind.STRUCTURE)));
    menu.add(
        new ContextMenuItem(
            Component.translatable("ftbqs.add_ponder"),
            Icons.ART,
            b -> ftbqs$create(MediaSpec.Kind.PONDER)));
    return menu;
  }

  private void ftbqs$create(MediaSpec.Kind kind) {
    var view = (ViewQuestPanel) (Object) this;
    int page = ftbqs$page();
    MediaActions.editor(
        MediaSpec.defaults(kind),
        spec -> {
          view.getViewedQuest()
              .modifyTranslatableListValue(
                  TranslationKey.QUEST_DESC,
                  lines -> ftbqs$append(lines, List.of(spec.descriptionTag()), page));
          view.refreshWidgets();
        });
  }

  @Inject(method = "editImage", at = @At("HEAD"), cancellable = true)
  private void ftbqs$edit(int line, ImageComponent component, CallbackInfo ci) {
    if (component.getImage() instanceof MediaIcon) {
      MediaActions.editDescription((ViewQuestPanel) (Object) this, line, component);
      ci.cancel();
    }
  }
}
