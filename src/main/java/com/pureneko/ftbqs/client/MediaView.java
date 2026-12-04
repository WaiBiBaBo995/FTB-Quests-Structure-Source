// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.pureneko.ftbqs.FTBQS;
import com.pureneko.ftbqs.media.MediaSpec;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.opengl.GL11;

/**
 * One controller per widget; the global playback lease prevents two scenes from ticking together.
 */
public final class MediaView {
  private static final Set<MediaView> VIEWS = Collections.newSetFromMap(new WeakHashMap<>());
  private static MediaView playing;
  private static MediaView nativeOwner;
  private static final java.util.Map<String, MediaView> PRESERVED = new java.util.HashMap<>();
  public static boolean nativeTransition;
  public final MediaSpec spec;
  private String resumeKey;
  private float yaw, pitch, zoom;
  private boolean dragging, started, paused, opened, pausedBeforeNative;
  private long lastVisible;
  private int holdTicks;
  private PonderBridge.Scene ponder;
  private String ponderError;

  public MediaView(MediaSpec spec) {
    this.spec = spec;
    yaw = spec.yaw();
    pitch = spec.pitch();
    zoom = spec.zoom();
    VIEWS.add(this);
  }

  public static MediaView acquire(String key, MediaSpec spec) {
    var old = nativeTransition ? PRESERVED.get(key) : null;
    if (old != null && old.spec.equals(spec)) return old;
    var view = new MediaView(spec);
    view.resumeKey = key;
    return view;
  }

  public static void clearAll() {
    nativeTransition = false;
    for (var view : Set.copyOf(VIEWS)) view.close();
    VIEWS.clear();
    PRESERVED.clear();
    playing = nativeOwner = null;
  }

  public void draw(GuiGraphics g, int x, int y, int w, int h, int mx, int my, float partial) {
    if (w < 2
        || h < 2
        || y >= Minecraft.getInstance().getWindow().getGuiScaledHeight()
        || y + h <= 0) return;
    // The FTB parent may clip most/all of a scrolled description widget.
    int top = Math.max(0, y),
        bottom = Math.min(y + h - 1, Minecraft.getInstance().getWindow().getGuiScaledHeight() - 1);
    boolean visible = false;
    for (int yy = top; yy <= bottom && !visible; yy += Math.max(1, (bottom - top) / 12)) {
      visible =
          pointInScissor(x + w / 2, yy)
              || pointInScissor(x + 1, yy)
              || pointInScissor(x + w - 1, yy);
    }
    if (!visible) return;
    lastVisible = System.currentTimeMillis();
    if (spec.background() != 0) g.fill(x, y, x + w, y + h, spec.background());
    boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST),
        cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
    boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
    var projection = new org.joml.Matrix4f(RenderSystem.getProjectionMatrix());
    var sorting = RenderSystem.getVertexSorting();
    var mc = Minecraft.getInstance();
    var previousCamera = mc.cameraEntity;
    // An addon renderer that throws with an unbalanced pose stack cannot corrupt FTB's outer stack.
    var isolated = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
    isolated.pose().last().pose().set(g.pose().last().pose());
    isolated.pose().last().normal().set(g.pose().last().normal());
    g.flush();
    g.enableScissor(x, y, x + w, y + h);
    try {
      RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
      RenderSystem.enableDepthTest();
      RenderSystem.disableCull();
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      Lighting.setupFor3DItems();
      if (spec.kind() == MediaSpec.Kind.STRUCTURE) {
        var entry = ClientTemplates.get(spec.resource());
        if (entry.nbt != null && entry.error.isEmpty()) {
          if (entry.view == null) entry.view = new StructureView(entry.nbt);
          entry.view.render(isolated, x, y, w, h, yaw, pitch, zoom);
          if (entry.view.missingBlocks > 0) {
            g.flush();
            RenderSystem.disableDepthTest();
            g.drawString(
                Minecraft.getInstance().font,
                Component.translatable("ftbqs.missing_blocks", entry.view.missingBlocks),
                x + 4,
                y + h - 12,
                0xffff88ff,
                true);
          }
        } else placeholder(g, x, y, w, h, entry.error);
      } else {
        ensurePonder();
        if (ponder == null) placeholder(g, x, y, w, h, ponderError);
        else {
          ponder.render(
              isolated, x, y, w, h, mx, my, started && !paused && !ponder.finished() ? partial : 0);
          g.flush();
          RenderSystem.disableDepthTest();
          g.pose().pushPose();
          g.pose().translate(0, 0, 1000);
          try {
            if (!started || paused || ponder.finished()) {
              int cx = x + w / 2, cy = y + h / 2;
              // Draw the play symbol directly: older Minecraft fonts substitute a flag glyph.
              for (int row = -6; row <= 6; row++) {
                int length = 1 + (6 - Math.abs(row)) * 2;
                g.fill(cx - 5, cy + row, cx - 5 + length, cy + row + 1, 0xffffffff);
              }
            }
            if (holdTicks > 0) {
              int cx = x + w / 2, cy = y + h / 2;
              for (int i = 0; i < holdTicks * 36 / 20; i++) {
                double a = Math.toRadians(i * 10 - 90);
                int px = cx + (int) (18 * Math.cos(a)), py = cy + (int) (18 * Math.sin(a));
                g.fill(px - 1, py - 1, px + 2, py + 2, 0xff80dbc3);
              }
            }
          } finally {
            g.pose().popPose();
          }
        }
      }
    } catch (RuntimeException e) {
      FTBQS.LOGGER.warn("Unable to render quest media {}", spec.resource(), e);
      ponderError = "render_error";
      if (spec.kind() == MediaSpec.Kind.STRUCTURE)
        ClientTemplates.get(spec.resource()).error = "render_error";
      else {
        if (ponder != null) ponder.close();
        ponder = null;
        if (playing == this) playing = null;
      }
      placeholder(g, x, y, w, h, "render_error");
    } finally {
      mc.cameraEntity = previousCamera;
      RenderSystem.setProjectionMatrix(projection, sorting);
      g.flush();
      // Leave no 3D depth behind: FTB draws quest nodes and text over chapter background media.
      RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
      g.disableScissor();
      Lighting.setupFor3DItems();
      if (depth) RenderSystem.enableDepthTest();
      else RenderSystem.disableDepthTest();
      if (cull) RenderSystem.enableCull();
      else RenderSystem.disableCull();
      if (blend) RenderSystem.enableBlend();
      else RenderSystem.disableBlend();
    }
  }

  private void ensurePonder() {
    if (ponder != null || ponderError != null) return;
    if (ClientSetup.ponder == null) {
      ponderError = "no_ponder";
      return;
    }
    try {
      ponder = ClientSetup.ponder.create(spec);
    } catch (RuntimeException e) {
      ponderError = "scene_missing";
      FTBQS.LOGGER.warn("Cannot compile Ponder scene {} / {}", spec.resource(), spec.scene(), e);
    }
  }

  public void tick(boolean hovered) {
    boolean visible = System.currentTimeMillis() - lastVisible < 150;
    if (ponder != null && visible && playing == this && started && !paused && !ponder.finished())
      ponder.tick();
    boolean held =
        hovered
            && visible
            && ponder != null
            && ClientSetup.ponder != null
            && ClientSetup.ponder.keyDown();
    if (!held) {
      holdTicks = 0;
      opened = false;
    } else if (!opened && ++holdTicks >= 20) {
      opened = true;
      pausedBeforeNative = paused;
      paused = true;
      nativeTransition = true;
      nativeOwner = this;
      PRESERVED.clear();
      for (var view : Set.copyOf(VIEWS))
        if (view.resumeKey != null)
          PRESERVED.merge(view.resumeKey, view, (a, b) -> a.lastVisible >= b.lastVisible ? a : b);
      // FTB may have rebuilt the same chapter several times while editing. The initiating widget
      // must win over any retired controller still awaiting collection.
      if (resumeKey != null) PRESERVED.put(resumeKey, this);
      ponder.openNative();
    }
  }

  public boolean press(boolean left, boolean alt) {
    if (!left) return false;
    if (spec.kind() == MediaSpec.Kind.STRUCTURE) {
      if (alt) {
        dragging = true;
        return true;
      }
      return false;
    }
    if (ponder == null) return false;
    if (playing != null && playing != this) playing.paused = true;
    playing = this;
    if (!started || ponder.finished()) {
      ponder.play();
      started = true;
      paused = false;
    } else paused = !paused;
    return true;
  }

  public boolean drag(double dx, double dy) {
    if (!dragging || !Screen.hasAltDown()) return false;
    yaw += (float) dx * .7f;
    pitch = Mth.clamp(pitch + (float) dy * .7f, -89, 89);
    return true;
  }

  public void release() {
    dragging = false;
  }

  public boolean scroll(double delta) {
    if (spec.kind() != MediaSpec.Kind.STRUCTURE || !Screen.hasAltDown()) return false;
    zoom = Mth.clamp(zoom * (float) Math.pow(1.12, delta), .1f, 8);
    return true;
  }

  public Component hint() {
    return spec.kind() == MediaSpec.Kind.STRUCTURE
        ? Component.translatable("ftbqs.structure_hint")
        : Component.translatable(
            "ftbqs.ponder_hint", ClientSetup.ponder == null ? "W" : ClientSetup.ponder.keyName());
  }

  public void close() {
    if (nativeTransition) return;
    VIEWS.remove(this);
    if (playing == this) playing = null;
    if (ponder != null) ponder.close();
    ponder = null;
    started = paused = opened = false;
    holdTicks = 0;
    ponderError = null;
  }

  public static void returnedFromNative() {
    nativeTransition = false;
    if (nativeOwner != null) {
      nativeOwner.paused = nativeOwner.pausedBeforeNative;
      nativeOwner.holdTicks = 0;
    }
    nativeOwner = null;
    PRESERVED.clear();
  }

  private static boolean pointInScissor(int x, int y) {
    if (!GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)) return true;
    int[] rect = new int[4];
    GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, rect);
    var window = Minecraft.getInstance().getWindow();
    double scale = window.getGuiScale();
    double px = x * scale, py = window.getHeight() - y * scale;
    return px >= rect[0] && px < rect[0] + rect[2] && py >= rect[1] && py < rect[1] + rect[3];
  }

  private static void placeholder(GuiGraphics g, int x, int y, int w, int h, String error) {
    g.flush();
    RenderSystem.disableDepthTest();
    g.fill(x, y, x + w, y + h, 0x80202a30);
    var font = Minecraft.getInstance().font;
    var lines =
        font.split(
            Component.translatable("ftbqs.error." + (error == null ? "scene_missing" : error)),
            Math.max(20, w - 12));
    int yy = y + Math.max(4, (h - lines.size() * 10) / 2);
    for (var line : lines) {
      g.drawString(font, line, x + Math.max(4, (w - font.width(line)) / 2), yy, 0xffe7d9bd, false);
      yy += 10;
    }
  }
}
