// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.pureneko.ftbqs.client.widget.MediaToolbarButton;
import com.pureneko.ftbqs.media.MediaIcon;
import com.pureneko.ftbqs.media.MediaSpec;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.widget.MultilineTextBox;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.client.gui.widget.ScreenWrapper;
import dev.ftb.mods.ftblibrary.client.gui.widget.Widget;
import dev.ftb.mods.ftblibrary.client.util.ImageComponent;
import dev.ftb.mods.ftbquests.client.ClientQuestFile;
import dev.ftb.mods.ftbquests.client.gui.MultilineTextEditorScreen;
import dev.ftb.mods.ftbquests.client.gui.quests.ViewQuestPanel;
import dev.ftb.mods.ftbquests.quest.translation.TranslationKey;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;

/** Uses the actual FTB toolbar and draft/accept/cancel lifecycle, not a replacement text editor. */
final class DescriptionToolbarCheck {
  interface Screenshot {
    void save(String name) throws Exception;
  }

  private final Screenshot screenshot;
  private MultilineTextEditorScreen editor;
  private List<String> original, committed;
  private String beforePonderCancel;
  private int phase, ticks;

  DescriptionToolbarCheck(Screenshot screenshot) {
    this.screenshot = screenshot;
  }

  void open() throws Exception {
    original = List.copyOf(quest().getRawDescription());
    openDescription();
  }

  boolean tick() throws Exception {
    if (++ticks < 15) return false;
    switch (phase) {
      case 0 -> {
        var toolbar = (Panel) field(editor, "toolbarPanel");
        var added =
            toolbar.getWidgets().stream().filter(MediaToolbarButton.class::isInstance).toList();
        require(added.size() == 2, "two description toolbar actions");
        var image = (Widget) field(toolbar, "imageButton");
        var structure = action(MediaSpec.Kind.STRUCTURE);
        var ponder = action(MediaSpec.Kind.PONDER);
        require(
            structure.posX == image.posX + image.width
                && ponder.posX == structure.posX + structure.width,
            "actions adjacent to native image button");
        assertNoOverlap(toolbar);
        screenshot.save("description-toolbar");
        text().setFocused(true);
        text().seekCursor(Whence.ABSOLUTE, 5);
        structure.onClicked(MouseButton.LEFT);
        require(currentGui() instanceof MediaEditorScreen, "toolbar opens structure editor");
        next();
      }
      case 1 -> {
        saveMedia("工具栏结构");
        next();
      }
      case 2 -> {
        require(currentGui() == editor, "structure editor returns to description draft");
        require(text().getText().contains("{image:ftbqs:v1:"), "structure tag inserted into draft");
        require(
            quest().getRawDescription().equals(original),
            "toolbar insertion does not commit quest early");
        var draft = text().getText();
        invoke(editor, "undoLast");
        require(!text().getText().equals(draft), "toolbar insertion uses native undo history");
        action(MediaSpec.Kind.STRUCTURE).onClicked(MouseButton.LEFT);
        next();
      }
      case 3 -> {
        saveMedia("工具栏结构");
        next();
      }
      case 4 -> {
        beforePonderCancel = text().getText();
        action(MediaSpec.Kind.PONDER).onClicked(MouseButton.LEFT);
        require(currentGui() instanceof MediaEditorScreen, "toolbar opens Ponder editor");
        next();
      }
      case 5 -> {
        ((MediaEditorScreen) currentGui()).onBack();
        next();
      }
      case 6 -> {
        require(
            currentGui() == editor && text().getText().equals(beforePonderCancel),
            "cancel media picker leaves draft unchanged");
        action(MediaSpec.Kind.PONDER).onClicked(MouseButton.LEFT);
        next();
      }
      case 7 -> {
        saveMedia("工具栏思索");
        next();
      }
      case 8 -> {
        require(currentGui() == editor, "Ponder editor returns to draft");
        require(
            quest().getRawDescription().equals(original),
            "both actions remain draft-only before accept");
        screenshot.save("description-toolbar-inserted");
        invoke(editor, "saveAndExit");
        next();
      }
      case 9 -> {
        require(
            hasMediaTitle("工具栏结构") && hasMediaTitle("工具栏思索"),
            "description accept saves and parses both media kinds");
        committed = List.copyOf(quest().getRawDescription());
        openDescription();
        action(MediaSpec.Kind.STRUCTURE).onClicked(MouseButton.LEFT);
        next();
      }
      case 10 -> {
        saveMedia("取消测试");
        next();
      }
      case 11 -> {
        invoke(editor, "cancel");
        require(
            Minecraft.getInstance().screen instanceof ConfirmScreen,
            "native description cancel asks to discard draft");
        var yes =
            Minecraft.getInstance().screen.children().stream()
                .filter(net.minecraft.client.gui.components.Button.class::isInstance)
                .map(net.minecraft.client.gui.components.Button.class::cast)
                .filter(
                    button ->
                        button
                            .getMessage()
                            .getString()
                            .equals(Component.translatable("gui.yes").getString()))
                .findFirst()
                .orElseThrow();
        yes.onPress(new net.minecraft.client.input.KeyEvent(257, 0, 0));
        next();
      }
      case 12 -> {
        require(
            quest().getRawDescription().equals(committed),
            "discarding description draft does not save toolbar insertion");
        quest()
            .modifyTranslatableListValue(
                TranslationKey.QUEST_DESC,
                lines -> {
                  lines.clear();
                  lines.addAll(original);
                });
        next();
      }
      case 13 -> {
        require(
            quest().getRawDescription().equals(original),
            "test fixture restored after toolbar checks");
        return true;
      }
      default -> throw new AssertionError("Unexpected toolbar phase " + phase);
    }
    return false;
  }

  private void next() {
    phase++;
    ticks = 0;
  }

  private void openDescription() throws Exception {
    var book = ClientQuestFile.openGui();
    book.viewQuest(quest());
    Method open = ViewQuestPanel.class.getDeclaredMethod("editDescription");
    open.setAccessible(true);
    open.invoke(book.viewQuestPanel);
    editor = (MultilineTextEditorScreen) currentGui();
  }

  private MediaToolbarButton action(MediaSpec.Kind kind) throws Exception {
    var toolbar = (Panel) field(editor, "toolbarPanel");
    return toolbar.getWidgets().stream()
        .filter(MediaToolbarButton.class::isInstance)
        .map(MediaToolbarButton.class::cast)
        .filter(button -> button.kind() == kind)
        .findFirst()
        .orElseThrow();
  }

  private MultilineTextBox text() throws Exception {
    return (MultilineTextBox) field(editor, "textBox");
  }

  private static Object currentGui() {
    return ((ScreenWrapper) Minecraft.getInstance().screen).getGui();
  }

  private static dev.ftb.mods.ftbquests.quest.Quest quest() {
    return ClientQuestFile.getInstance().getQuest(0x71B51A2C00000004L);
  }

  private static Object field(Object object, String name) throws Exception {
    var field = object.getClass().getDeclaredField(name);
    field.setAccessible(true);
    return field.get(object);
  }

  private static void invoke(Object object, String name) throws Exception {
    var method = object.getClass().getDeclaredMethod(name);
    method.setAccessible(true);
    method.invoke(object);
  }

  private static void saveMedia(String title) throws Exception {
    var media = (MediaEditorScreen) currentGui();
    ((dev.ftb.mods.ftblibrary.client.gui.widget.TextBox) field(media, "titleField")).setText(title);
    invoke(media, "save");
  }

  private static boolean hasMediaTitle(String title) {
    return quest().getDescription().stream()
        .anyMatch(
            component ->
                component.getContents() instanceof ImageComponent image
                    && image.getImage() instanceof MediaIcon media
                    && media.spec().title().equals(title));
  }

  private static void assertNoOverlap(Panel panel) {
    var widgets = panel.getWidgets();
    for (int i = 0; i < widgets.size(); i++)
      for (int j = i + 1; j < widgets.size(); j++) {
        var a = widgets.get(i);
        var b = widgets.get(j);
        require(
            a.posX + a.width <= b.posX || b.posX + b.width <= a.posX,
            "native toolbar actions do not overlap");
      }
  }

  private static void require(boolean test, String description) {
    if (!test) throw new IllegalStateException(description);
  }
}
