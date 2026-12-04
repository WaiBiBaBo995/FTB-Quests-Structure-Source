// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.pureneko.ftbqs.media.MediaIcon;
import com.pureneko.ftbqs.media.MediaSpec;
import dev.ftb.mods.ftblibrary.client.util.ImageComponent;
import dev.ftb.mods.ftbquests.client.gui.quests.QuestScreen;
import dev.ftb.mods.ftbquests.client.gui.quests.ViewQuestPanel;
import dev.ftb.mods.ftbquests.net.CreateObjectMessage;
import dev.ftb.mods.ftbquests.net.EditObjectMessage;
import dev.ftb.mods.ftbquests.quest.ChapterImage;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;

public final class MediaActions {
  public static void editor(MediaSpec spec, Consumer<MediaSpec> saved) {
    var mc = Minecraft.getInstance();
    new MediaEditorScreen(mc.screen, spec, saved).openGui();
  }

  public static void createCanvas(QuestScreen screen, double x, double y, MediaSpec.Kind kind) {
    if (screen.getSelectedChapter().isEmpty()) return;
    var chapter = screen.getSelectedChapter().get();
    editor(
        MediaSpec.defaults(kind),
        spec -> {
          var image = new ChapterImage(0, chapter).setImage(new MediaIcon(spec)).setPosition(x, y);
          image.setRawTitle(spec.title());
          image.setDimensions(spec.width() / 40d, spec.height() / 40d);
          net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
              CreateObjectMessage.requestCreation(image, false));
        });
  }

  public static void editCanvas(ChapterImage image) {
    if (!(image.getImage() instanceof MediaIcon media)) return;
    editor(
        media.spec(),
        spec -> {
          image.setImage(new MediaIcon(spec));
          image.setRawTitle(spec.title());
          if (spec.width() != media.spec().width() || spec.height() != media.spec().height())
            image.setDimensions(spec.width() / 40d, spec.height() / 40d);
          image.clearCachedData();
          image.editedFromGUI();
          EditObjectMessage.sendToServer(image);
        });
  }

  public static void editDescription(ViewQuestPanel panel, int line, ImageComponent component) {
    if (!(component.getImage() instanceof MediaIcon media)) return;
    editor(
        media.spec(),
        spec -> {
          component.setImage(new MediaIcon(spec));
          component.setWidth(spec.width());
          component.setHeight(spec.height());
          panel
              .getViewedQuest()
              .modifyTranslatableListValue(
                  dev.ftb.mods.ftbquests.quest.translation.TranslationKey.QUEST_DESC,
                  lines -> lines.set(line, component.toString()));
          panel.refreshWidgets();
        });
  }

  private MediaActions() {}
}
