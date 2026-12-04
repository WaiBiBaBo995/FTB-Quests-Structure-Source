// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.pureneko.ftbqs.media.MediaSpec;
import dev.ftb.mods.ftblibrary.client.gui.WidgetType;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;
import dev.ftb.mods.ftblibrary.client.gui.widget.BaseScreen;
import dev.ftb.mods.ftblibrary.client.gui.widget.Button;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.client.gui.widget.PanelScrollBar;
import dev.ftb.mods.ftblibrary.client.gui.widget.SimpleTextButton;
import dev.ftb.mods.ftblibrary.client.gui.widget.TextBox;
import dev.ftb.mods.ftblibrary.client.gui.widget.Widget;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import dev.ftb.mods.ftbquests.client.gui.FTBQuestsTheme;
import dev.ftb.mods.ftbquests.quest.theme.property.ThemeProperties;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Native FTB controls and quest-book theme, with a widget-independent draft for rebuilds. */
public final class MediaEditorScreen extends BaseScreen {
  private record Row(Identifier id, String title, Icon icon) {}

  private final Consumer<MediaSpec> saved;
  private final Map<String, String> form = new LinkedHashMap<>();
  private MediaSpec.Kind kind;
  private FormTextBox filter,
      resource,
      scene,
      titleField,
      widthField,
      heightField,
      yaw,
      pitch,
      zoom,
      background;
  private SimpleTextButton kindButton, itemsTab, scenesTab, saveButton, cancelButton, copyButton;
  private ChoicePanel choices;
  private PanelScrollBar scrollbar;
  private PreviewWidget previewWidget;
  private List<Row> available = List.of(), rows = List.of();
  private int leftWidth,
      rightX,
      rightWidth,
      previewHeight,
      formY,
      listY,
      fieldHeight,
      catalogCount = -1;
  private boolean sceneList, dirty = true, choicesDirty = true, saveEnabled;
  private String search = "", lastResource, validation = "";
  private long changed, copiedUntil;
  private MediaView preview;
  private MediaSpec current;

  public MediaEditorScreen(Screen parent, MediaSpec initial, Consumer<MediaSpec> saved) {
    super(parent);
    this.saved = saved;
    setDraft(initial);
    setRenderBlur(false);
  }

  private void setDraft(MediaSpec spec) {
    kind = spec.kind();
    form.put("resource", spec.resource().toString());
    form.put("scene", spec.scene() == null ? "" : spec.scene().toString());
    form.put("title", spec.title());
    form.put("width", Integer.toString(spec.width()));
    form.put("height", Integer.toString(spec.height()));
    form.put("yaw", Float.toString(spec.yaw()));
    form.put("pitch", Float.toString(spec.pitch()));
    form.put("zoom", Float.toString(spec.zoom()));
    form.put("background", String.format("%08x", spec.background()));
    lastResource = form.get("resource");
  }

  @Override
  public Theme getTheme() {
    return FTBQuestsTheme.INSTANCE;
  }

  @Override
  public boolean onInit() {
    setSize(
        Math.min(700, getWindow().getGuiScaledWidth() - 16),
        Math.min(440, getWindow().getGuiScaledHeight() - 16));
    return true;
  }

  @Override
  public void addWidgets() {
    boolean compact = height < 300;
    leftWidth = Math.max(100, (width - 30) * 2 / 5);
    rightX = leftWidth + 18;
    rightWidth = width - rightX - 10;
    previewHeight = Math.max(24, Math.min(200, height - (compact ? 185 : 210)));
    fieldHeight = compact ? 14 : 18;
    formY = 30 + previewHeight + 8;
    listY = kind == MediaSpec.Kind.PONDER ? 102 : 78;
    kindButton =
        button("ftbqs.kind." + kind.name().toLowerCase(Locale.ROOT), Icons.ART, this::toggleKind);
    kindButton.setPosAndSize(8, 30, leftWidth, 20);
    filter =
        new FormTextBox(
            this,
            "ftbqs.search",
            value -> {
              search = value;
              filterRows();
            });
    filter.setText(search, false);
    filter.ghostText = Component.translatable("ftbqs.search").getString();
    filter.setPosAndSize(8, 54, leftWidth, 18);
    add(filter);
    if (kind == MediaSpec.Kind.PONDER) {
      itemsTab = tab("ftbqs.items_tab", false);
      scenesTab = tab("ftbqs.scenes_tab", true);
      itemsTab.setPosAndSize(8, 78, leftWidth / 2 - 1, 18);
      scenesTab.setPosAndSize(9 + leftWidth / 2, 78, leftWidth - leftWidth / 2 - 1, 18);
    }
    choices = new ChoicePanel(this);
    choices.setPosAndSize(8, listY, leftWidth - 8, height - 37 - listY);
    choices.setOnlyRenderWidgetsInside(true);
    choices.setOnlyInteractWithWidgetsInside(true);
    choices.setScrollStep(26);
    add(choices);
    scrollbar = new PanelScrollBar(this, choices);
    scrollbar.setPosAndSize(leftWidth + 2, listY, 6, height - 37 - listY);
    add(scrollbar);
    previewWidget = new PreviewWidget(this);
    previewWidget.setPosAndSize(rightX, 30, rightWidth, previewHeight);
    add(previewWidget);
    int labelWidth = Math.min(64, rightWidth / 3), step = compact ? 17 : 21;
    resource =
        field("resource", "ftbqs.resource", rightX + labelWidth, formY, rightWidth - labelWidth);
    scene =
        field("scene", "ftbqs.scene", rightX + labelWidth, formY + step, rightWidth - labelWidth);
    scene.editable = kind == MediaSpec.Kind.PONDER;
    titleField =
        field(
            "title", "ftbqs.title", rightX + labelWidth, formY + step * 2, rightWidth - labelWidth);
    int col = rightWidth / 4,
        gridY = formY + (compact ? 63 : 75),
        grid2Y = formY + (compact ? 90 : 107);
    widthField = field("width", "ftbqs.width", rightX, gridY, col - 4);
    heightField = field("height", "ftbqs.height", rightX + col, gridY, col - 4);
    yaw = field("yaw", "ftbqs.yaw", rightX + col * 2, gridY, col - 4);
    pitch = field("pitch", "ftbqs.pitch", rightX + col * 3, gridY, rightWidth - col * 3);
    zoom = field("zoom", "ftbqs.zoom", rightX, grid2Y, col * 2 - 4);
    background =
        field("background", "ftbqs.background", rightX + col * 2, grid2Y, rightWidth - col * 2);
    yaw.editable = pitch.editable = zoom.editable = kind == MediaSpec.Kind.STRUCTURE;
    copyButton =
        button(
            "ftbqs.copy_tag",
            Icons.NOTES,
            () -> {
              try {
                Widget.setClipboardString(readSpec().descriptionTag());
                copiedUntil = System.currentTimeMillis() + 2000;
              } catch (RuntimeException e) {
                validation = "ftbqs.invalid_fields";
              }
            });
    copyButton.setPosAndSize(8, height - 27, leftWidth, 20);
    cancelButton = SimpleTextButton.cancel(this, b -> onBack());
    cancelButton.setPosAndSize(rightX, height - 27, rightWidth / 2 - 2, 20);
    add(cancelButton);
    saveButton =
        new SimpleTextButton(this, Component.translatable("gui.accept"), Icons.ACCEPT) {
          @Override
          public WidgetType getWidgetType() {
            return saveEnabled ? super.getWidgetType() : WidgetType.DISABLED;
          }

          @Override
          public void onClicked(MouseButton button) {
            if (saveEnabled && button.isLeft()) save();
          }
        };
    saveButton.setPosAndSize(
        rightX + rightWidth / 2 + 2, height - 27, rightWidth - rightWidth / 2 - 2, 20);
    add(saveButton);
    loadChoices();
    dirty = true;
    changed = 0;
    updatePreview();
  }

  @Override
  public void alignWidgets() {}

  private SimpleTextButton button(String key, Icon icon, Runnable action) {
    var button =
        SimpleTextButton.create(
            this,
            Component.translatable(key),
            icon,
            b -> {
              if (b.isLeft()) action.run();
            });
    add(button);
    return button;
  }

  private SimpleTextButton tab(String key, boolean scenes) {
    var button =
        new SimpleTextButton(this, Component.translatable(key), Icon.empty()) {
          @Override
          public WidgetType getWidgetType() {
            return sceneList == scenes ? WidgetType.MOUSE_OVER : super.getWidgetType();
          }

          @Override
          public void onClicked(MouseButton button) {
            if (!button.isLeft()) return;
            sceneList = scenes;
            search = "";
            filter.setText("", false);
            loadChoices();
          }
        };
    add(button);
    return button;
  }

  private FormTextBox field(String name, String label, int x, int y, int w) {
    var box =
        new FormTextBox(
            this,
            label,
            value -> {
              form.put(name, value);
              if (name.equals("resource")) resourceChanged(value);
              markDirty();
            });
    box.setMaxLength(512);
    // Rebuilds initialize silently; opening the editor must not clear the existing scene.
    box.setText(form.get(name), false);
    box.setPosAndSize(x, y, Math.max(16, w), fieldHeight);
    add(box);
    return box;
  }

  private void resourceChanged(String value) {
    var oldId = Identifier.tryParse(lastResource.trim());
    var newId = Identifier.tryParse(value.trim());
    boolean different =
        oldId != null && newId != null
            ? !oldId.equals(newId)
            : !lastResource.trim().equals(value.trim());
    lastResource = value;
    if (kind != MediaSpec.Kind.PONDER || !different) return;
    form.put("scene", "");
    if (scene != null) scene.setText("", false);
    discardPreview();
    saveEnabled = false;
    validation = "ftbqs.select_scene";
    choicesDirty = true;
    sceneList = true;
    search = "";
    if (filter != null) filter.setText("", false);
    available = List.of();
    filterRows();
  }

  private void selectResource(Identifier id) {
    resource.setText(id.toString());
    if (kind == MediaSpec.Kind.PONDER) {
      sceneList = true;
      search = "";
      filter.setText("", false);
      loadChoices();
    }
  }

  private void toggleKind() {
    discardPreview();
    setDraft(
        MediaSpec.defaults(
            kind == MediaSpec.Kind.STRUCTURE ? MediaSpec.Kind.PONDER : MediaSpec.Kind.STRUCTURE));
    sceneList = false;
    search = "";
    dirty = choicesDirty = true;
    saveEnabled = false;
    refreshWidgets();
  }

  private void markDirty() {
    dirty = true;
    saveEnabled = false;
    changed = System.currentTimeMillis();
  }

  private MediaSpec readSpec() {
    var id = Identifier.parse(form.get("resource").trim());
    var selected =
        kind == MediaSpec.Kind.PONDER ? Identifier.parse(form.get("scene").trim()) : null;
    int w = Integer.parseInt(form.get("width")), h = Integer.parseInt(form.get("height"));
    float y = Float.parseFloat(form.get("yaw")),
        p = Float.parseFloat(form.get("pitch")),
        z = Float.parseFloat(form.get("zoom"));
    String color = form.get("background").replace("#", "");
    if (w < 32 || w > 1000 || h < 32 || h > 1000 || z < .1f || z > 8 || color.length() != 8)
      throw new IllegalArgumentException("Invalid dimensions/color");
    return new MediaSpec(
        kind,
        id,
        selected,
        form.get("title"),
        y,
        p,
        z,
        (int) Long.parseUnsignedLong(color, 16),
        w,
        h);
  }

  private void updatePreview() {
    if (!dirty || System.currentTimeMillis() - changed < 250) return;
    dirty = false;
    try {
      if (kind == MediaSpec.Kind.PONDER && form.get("scene").isBlank()) {
        validation = "ftbqs.select_scene";
        saveEnabled = false;
        return;
      }
      var next = readSpec();
      if (!next.equals(current)) {
        discardPreview();
        current = next;
        preview = new MediaView(next);
      }
      validation = "";
      saveEnabled = true;
    } catch (RuntimeException e) {
      validation = "ftbqs.invalid_fields";
      saveEnabled = false;
    }
  }

  private void discardPreview() {
    if (preview != null) preview.close();
    preview = null;
    current = null;
  }

  private void loadChoices() {
    choicesDirty = false;
    List<Row> next = new ArrayList<>();
    if (kind == MediaSpec.Kind.STRUCTURE) {
      for (var id : ClientTemplates.catalogIds()) next.add(new Row(id, id.getPath(), Icons.ART));
      catalogCount = ClientTemplates.catalogSize();
    } else if (ClientSetup.ponder != null) {
      if (sceneList) {
        var id = Identifier.tryParse(form.get("resource").trim());
        if (id != null) {
          try {
            for (var choice : ClientSetup.ponder.scenes(id))
              next.add(new Row(choice.id(), choice.title(), Icons.ART));
          } catch (RuntimeException ignored) {
          }
        }
      } else {
        for (var choice : ClientSetup.ponder.components()) {
          Icon icon =
              BuiltInRegistries.ITEM.containsKey(choice.id())
                  ? ItemIcon.ofItem(BuiltInRegistries.ITEM.getValue(choice.id()))
                  : Icons.ART;
          next.add(new Row(choice.id(), choice.title(), icon));
        }
      }
    }
    available = List.copyOf(next);
    filterRows();
  }

  private void filterRows() {
    String needle = search.toLowerCase(Locale.ROOT);
    rows =
        available.stream()
            .filter(
                row ->
                    row.id.toString().toLowerCase(Locale.ROOT).contains(needle)
                        || row.title.toLowerCase(Locale.ROOT).contains(needle))
            .toList();
    if (choices != null) {
      choices.setScrollY(0);
      choices.refreshWidgets();
    }
    if (scrollbar != null) scrollbar.setValue(0);
  }

  @Override
  public void tick() {
    if (kind == MediaSpec.Kind.STRUCTURE && catalogCount != ClientTemplates.catalogSize())
      loadChoices();
    else if (choicesDirty && System.currentTimeMillis() - changed >= 250) loadChoices();
    updatePreview();
    super.tick();
  }

  @Override
  public void drawForeground(GuiGraphicsExtractor g, Theme theme, int x, int y, int w, int h) {
    theme.drawString(g, Component.translatable("ftbqs.editor"), x + 8, y + 9);
    boolean compact = height < 300;
    int step = compact ? 17 : 21, col = rightWidth / 4;
    label(g, theme, "ftbqs.resource", x + rightX, y + formY + 4, Math.min(64, rightWidth / 3) - 2);
    label(
        g,
        theme,
        "ftbqs.scene",
        x + rightX,
        y + formY + step + 4,
        Math.min(64, rightWidth / 3) - 2);
    label(
        g,
        theme,
        "ftbqs.title",
        x + rightX,
        y + formY + step * 2 + 4,
        Math.min(64, rightWidth / 3) - 2);
    int gy = formY + (compact ? 52 : 64), gy2 = formY + (compact ? 79 : 96);
    label(g, theme, "ftbqs.width", x + rightX, y + gy, col - 4);
    label(g, theme, "ftbqs.height", x + rightX + col, y + gy, col - 4);
    label(g, theme, "ftbqs.yaw", x + rightX + col * 2, y + gy, col - 4);
    label(g, theme, "ftbqs.pitch", x + rightX + col * 3, y + gy, col - 4);
    label(g, theme, "ftbqs.zoom", x + rightX, y + gy2, col * 2 - 4);
    label(g, theme, "ftbqs.background", x + rightX + col * 2, y + gy2, col * 2 - 4);
    if (!validation.isEmpty())
      theme.drawString(
          g,
          Component.translatable(validation).withStyle(ChatFormatting.RED),
          x + rightX,
          y + h - 40);
    else if (current != null
        && kind == MediaSpec.Kind.PONDER
        && (current.width() < 240 || current.height() < 160))
      theme.drawString(
          g,
          Component.translatable("ftbqs.small_ponder").withStyle(ChatFormatting.GOLD),
          x + rightX,
          y + h - 40);
    if (System.currentTimeMillis() < copiedUntil)
      theme.drawString(g, Component.translatable("ftbqs.copied"), x + 8, y + h - 40);
  }

  private static void label(
      GuiGraphicsExtractor g, Theme theme, String key, int x, int y, int width) {
    theme.drawString(g, theme.trimStringToWidth(Component.translatable(key), width), x, y);
  }

  private void save() {
    try {
      MediaSpec result = readSpec();
      closeGui(true);
      saved.accept(result);
    } catch (RuntimeException e) {
      validation = "ftbqs.invalid_fields";
    }
  }

  @Override
  public void onClosed() {
    discardPreview();
    super.onClosed();
  }

  private final class FormTextBox extends TextBox {
    private final String label;
    private final Consumer<String> listener;
    private boolean editable = true;

    FormTextBox(Panel parent, String label, Consumer<String> listener) {
      super(parent);
      this.label = label;
      this.listener = listener;
    }

    @Override
    public void draw(GuiGraphicsExtractor graphics, Theme theme, int x, int y, int w, int h) {
      textColor =
          editable ? ThemeProperties.TEXT_COLOR.get() : ThemeProperties.DISABLED_TEXT_COLOR.get();
      super.draw(graphics, theme, x, y, w, h);
    }

    @Override
    public void drawTextBox(
        GuiGraphicsExtractor graphics, Theme theme, int x, int y, int w, int h) {
      super.drawTextBox(graphics, theme, x, y, w, h);
      var background =
          ThemeProperties.WIDGET_BACKGROUND.get().lerp(Color4I.BLACK, .4f).withAlpha(220);
      var border =
          ThemeProperties.WIDGET_BORDER
              .get()
              .lerp(ThemeProperties.TEXT_COLOR.get(), .55f)
              .withAlpha(255);
      if (!editable) border = border.lerp(background, .3f).withAlpha(255);
      else if (isFocused()) border = ThemeProperties.HOVER_TEXT_COLOR.get().withAlpha(255);
      else if (isMouseOver())
        border = border.lerp(ThemeProperties.TEXT_COLOR.get(), .55f).withAlpha(255);
      dev.ftb.mods.ftblibrary.client.icon.IconHelper.renderIcon(
          background, graphics, x + 1, y + 1, w - 2, h - 2);
      dev.ftb.mods.ftblibrary.client.icon.IconHelper.renderIcon(border, graphics, x, y, w, 1);
      dev.ftb.mods.ftblibrary.client.icon.IconHelper.renderIcon(
          border, graphics, x, y + h - 1, w, 1);
      dev.ftb.mods.ftblibrary.client.icon.IconHelper.renderIcon(
          border, graphics, x, y + 1, 1, h - 2);
      dev.ftb.mods.ftblibrary.client.icon.IconHelper.renderIcon(
          border, graphics, x + w - 1, y + 1, 1, h - 2);
    }

    @Override
    public void onTextChanged() {
      listener.accept(getText());
    }

    @Override
    public boolean allowInput() {
      return editable;
    }

    @Override
    public void onEnterPressed() {
      updatePreview();
    }

    @Override
    public WidgetType getWidgetType() {
      return editable ? super.getWidgetType() : WidgetType.DISABLED;
    }

    @Override
    public void addMouseOverText(TooltipList tooltip) {
      tooltip.add(Component.translatable(label));
    }
  }

  private final class ChoicePanel extends Panel {
    ChoicePanel(Panel parent) {
      super(parent);
    }

    @Override
    public void addWidgets() {
      for (Row row : rows) add(new ChoiceButton(this, row));
    }

    @Override
    public void alignWidgets() {
      for (int i = 0; i < widgets.size(); i++)
        widgets.get(i).setPosAndSize(2, 2 + i * 26, width - 4, 25);
    }

    @Override
    public void drawBackground(GuiGraphicsExtractor g, Theme theme, int x, int y, int w, int h) {
      theme.drawPanelBackground(g, x, y, w, h);
      if (rows.isEmpty()) {
        String key =
            kind == MediaSpec.Kind.PONDER && ClientSetup.ponder == null
                ? "ftbqs.error.no_ponder"
                : "ftbqs.no_matches";
        for (var line : theme.listFormattedStringToWidth(Component.translatable(key), w - 8)) {
          theme.drawString(g, line, x + 4, y + 5);
          y += theme.getFontHeight() + 1;
        }
      }
    }
  }

  private final class ChoiceButton extends Button {
    private final Row row;

    ChoiceButton(Panel parent, Row row) {
      super(parent, Component.literal(row.title), row.icon);
      this.row = row;
    }

    @Override
    public void onClicked(MouseButton button) {
      if (!button.isLeft()) return;
      if (kind == MediaSpec.Kind.PONDER && sceneList) scene.setText(row.id.toString());
      else selectResource(row.id);
    }

    @Override
    public void draw(GuiGraphicsExtractor g, Theme theme, int x, int y, int w, int h) {
      String selected =
          kind == MediaSpec.Kind.PONDER && sceneList ? form.get("scene") : form.get("resource");
      boolean active = Objects.equals(Identifier.tryParse(selected), row.id);
      theme.drawButton(g, x, y, w, h, active ? WidgetType.MOUSE_OVER : getWidgetType());
      dev.ftb.mods.ftblibrary.client.icon.IconHelper.renderIcon(row.icon, g, x + 4, y + 4, 16, 16);
      theme.drawString(g, theme.trimStringToWidth(row.title, w - 30), x + 26, y + 3);
      theme.drawString(
          g,
          theme.trimStringToWidth(row.id.toString(), w - 30),
          x + 26,
          y + 14,
          theme.getContentColor(WidgetType.DISABLED),
          0);
    }

    @Override
    public void addMouseOverText(TooltipList tooltip) {
      tooltip.add(Component.literal(row.title));
      tooltip.add(Component.literal(row.id.toString()));
    }
  }

  private final class PreviewWidget extends Widget {
    PreviewWidget(Panel parent) {
      super(parent);
    }

    @Override
    public void draw(GuiGraphicsExtractor g, Theme theme, int x, int y, int w, int h) {
      theme.drawPanelBackground(g, x, y, w, h);
      if (preview != null && validation.isEmpty())
        preview.draw(g, x + 3, y + 3, w - 6, h - 6, getMouseX(), getMouseY(), getPartialTicks());
    }

    @Override
    public void tick() {
      if (preview != null) preview.tick(false);
    }

    @Override
    public boolean mousePressed(MouseButton button) {
      return isMouseOver()
          && preview != null
          && preview.press(button.isLeft(), Minecraft.getInstance().hasAltDown());
    }

    @Override
    public boolean mouseDragged(int button, double dx, double dy) {
      return preview != null && preview.drag(dx, dy);
    }

    @Override
    public void mouseReleased(MouseButton button) {
      if (preview != null) preview.release();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
      return isMouseOver() && preview != null && preview.scroll(dy);
    }

    @Override
    public void addMouseOverText(TooltipList tooltip) {
      if (current != null) {
        tooltip.add(Component.literal(current.resource().toString()));
        tooltip.add(preview.hint());
      }
    }
  }
}
