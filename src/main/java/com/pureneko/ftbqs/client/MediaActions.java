// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.pureneko.ftbqs.media.*;
import com.pureneko.ftbqs.mixin.QuestScreenAccessor;
import dev.ftb.mods.ftblibrary.util.client.ImageComponent;
import dev.ftb.mods.ftbquests.client.gui.quests.*;
import dev.ftb.mods.ftbquests.net.EditObjectMessage;
import dev.ftb.mods.ftbquests.quest.ChapterImage;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.*;

public final class MediaActions {
  public static void editor(MediaSpec spec, Consumer<MediaSpec> saved) {
    new MediaEditorScreen(Minecraft.getInstance().screen, spec, saved).openGui();
  }

  private static void apply(ChapterImage image, MediaSpec spec) {
    CompoundTag nbt = image.writeData(new CompoundTag());
    nbt.putString("image", spec.encode());
    nbt.putDouble("width", spec.width() / 40d);
    nbt.putDouble("height", spec.height() / 40d);
    ListTag hover = new ListTag();
    if (!spec.title().isBlank()) hover.add(StringTag.valueOf(spec.title()));
    nbt.put("hover", hover);
    image.readData(nbt);
  }

  public static void createCanvas(QuestScreen screen, double x, double y, MediaSpec.Kind kind) {
    var chapter = ((QuestScreenAccessor) screen).ftbqs$chapter();
    if (chapter == null) return;
    editor(
        MediaSpec.defaults(kind),
        spec -> {
          var image = new ChapterImage(chapter).setPosition(x, y);
          apply(image, spec);
          chapter.addImage(image);
          new EditObjectMessage(chapter).sendToServer();
          screen.refreshQuestPanel();
        });
  }

  public static void editCanvas(ChapterImage image) {
    if (!(image.getImage() instanceof MediaIcon media)) return;
    editor(
        media.spec(),
        spec -> {
          apply(image, spec);
          new EditObjectMessage(image.getChapter()).sendToServer();
        });
  }

  public static void editDescription(ViewQuestPanel panel, int line, ImageComponent component) {
    if (!(component.image instanceof MediaIcon media)) return;
    editor(
        media.spec(),
        spec -> {
          component.image = new MediaIcon(spec);
          component.width = spec.width();
          component.height = spec.height();
          panel.getViewedQuest().getRawDescription().set(line, component.toString());
          new EditObjectMessage(panel.getViewedQuest()).sendToServer();
          panel.refreshWidgets();
        });
  }

  private MediaActions() {}
}
