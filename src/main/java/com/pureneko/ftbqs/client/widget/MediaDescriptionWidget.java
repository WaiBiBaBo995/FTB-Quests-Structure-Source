// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client.widget;

import com.pureneko.ftbqs.client.MediaActions;
import com.pureneko.ftbqs.client.MediaView;
import com.pureneko.ftbqs.media.MediaIcon;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.client.util.ImageComponent;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import dev.ftb.mods.ftbquests.client.gui.ImageComponentWidget;
import dev.ftb.mods.ftbquests.client.gui.quests.ViewQuestPanel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public final class MediaDescriptionWidget extends ImageComponentWidget {
  private final ViewQuestPanel view;
  private final int line;
  private final MediaView media;

  public MediaDescriptionWidget(
      ViewQuestPanel view, Panel parent, ImageComponent component, int line) {
    super(view, parent, component, line);
    this.view = view;
    this.line = line;
    media =
        MediaView.acquire(
            "description:" + view.getViewedQuest().id + ":" + line,
            ((MediaIcon) component.getImage()).spec());
  }

  @Override
  public void draw(GuiGraphicsExtractor graphics, Theme theme, int x, int y, int w, int h) {
    media.draw(graphics, x, y, w, h, getMouseX(), getMouseY(), getPartialTicks());
  }

  @Override
  public void tick() {
    super.tick();
    media.tick(isMouseOver());
  }

  @Override
  public boolean mousePressed(MouseButton button) {
    if (isMouseOver() && view.canEdit() && button.isRight()) {
      // Native context menu still supplies deletion; its Edit action is redirected by the panel
      // mixin.
      return super.mousePressed(button);
    }
    if (isMouseOver() && media.press(button.isLeft(), Minecraft.getInstance().hasAltDown()))
      return true;
    return false;
  }

  @Override
  public boolean mouseDoubleClicked(MouseButton button) {
    if (isMouseOver()
        && view.canEdit()
        && button.isLeft()
        && !Minecraft.getInstance().hasAltDown()) {
      MediaActions.editDescription(view, line, getComponent());
      return true;
    }
    return false;
  }

  @Override
  public boolean mouseDragged(int button, double dx, double dy) {
    return media.drag(dx, dy) || super.mouseDragged(button, dx, dy);
  }

  @Override
  public void mouseReleased(MouseButton button) {
    media.release();
    super.mouseReleased(button);
  }

  @Override
  public boolean mouseScrolled(double mx, double my, double dx, double dy) {
    return isMouseOver() && media.scroll(dy) || super.mouseScrolled(mx, my, dx, dy);
  }

  @Override
  public void addMouseOverText(TooltipList list) {
    if (!media.spec.title().isBlank()) list.add(Component.literal(media.spec.title()));
    list.add(media.hint());
  }

  @Override
  public void onClosed() {
    media.close();
    super.onClosed();
  }
}
