// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client.widget;

import com.pureneko.ftbqs.client.MediaView;
import com.pureneko.ftbqs.media.MediaIcon;
import dev.ftb.mods.ftblibrary.client.gui.input.MouseButton;
import dev.ftb.mods.ftblibrary.client.gui.theme.Theme;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import dev.ftb.mods.ftbquests.client.gui.quests.ChapterImageButton;
import dev.ftb.mods.ftbquests.quest.ChapterImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public final class MediaChapterImageButton extends ChapterImageButton {
  private final MediaView media;

  public MediaChapterImageButton(Panel panel, ChapterImage image) {
    super(panel, image);
    media = MediaView.acquire("canvas:" + image.getId(), ((MediaIcon) image.getImage()).spec());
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
    if (isMouseOver() && media.press(button.isLeft(), Minecraft.getInstance().hasAltDown()))
      return true;
    return super.mousePressed(button);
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
