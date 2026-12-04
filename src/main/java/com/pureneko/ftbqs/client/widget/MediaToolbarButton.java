// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client.widget;

import com.pureneko.ftbqs.client.DescriptionMediaEditor;
import com.pureneko.ftbqs.media.MediaSpec;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;
import dev.ftb.mods.ftblibrary.client.gui.widget.Button;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;

/** Two small native-style actions alongside FTB's existing image action. */
public final class MediaToolbarButton extends Button {
  private final MediaSpec.Kind kind;

  public MediaToolbarButton(Panel parent, MediaSpec.Kind kind) {
    super(
        parent,
        Component.translatable(
            kind == MediaSpec.Kind.STRUCTURE ? "ftbqs.add_structure" : "ftbqs.add_ponder"),
        kind == MediaSpec.Kind.STRUCTURE
            ? ItemIcon.ofItem(Blocks.STRUCTURE_BLOCK.asItem())
            : Icon.empty());
    this.kind = kind;
  }

  public MediaSpec.Kind kind() {
    return kind;
  }

  @Override
  public void onClicked(MouseButton button) {
    if (button.isLeft()) ((DescriptionMediaEditor) getGui()).ftbqs$openMedia(kind);
  }

  @Override
  public void draw(GuiGraphicsExtractor g, Theme theme, int x, int y, int w, int h) {
    theme.drawButton(g, x, y, w, h, getWidgetType());
    if (kind == MediaSpec.Kind.STRUCTURE)
      dev.ftb.mods.ftblibrary.client.icon.IconHelper.renderIcon(
          icon, g, x + 2, y + 2, w - 4, h - 4);
    else {
      int cx = x + w / 2, cy = y + h / 2;
      int color = theme.getContentColor(getWidgetType()).rgba();
      for (int row = -4; row <= 4; row++) {
        int length = 1 + (4 - Math.abs(row)) * 2;
        g.fill(cx - 3, cy + row, cx - 3 + length, cy + row + 1, color);
      }
    }
  }
}
