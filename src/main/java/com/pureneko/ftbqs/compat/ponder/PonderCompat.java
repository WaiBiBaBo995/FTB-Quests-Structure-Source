// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.compat.ponder;

import com.pureneko.ftbqs.client.MediaView;
import com.pureneko.ftbqs.client.PonderBridge;
import com.pureneko.ftbqs.media.MediaSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.createmod.ponder.enums.PonderKeybinds;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** This class is instantiated only when ModList reports Ponder installed. */
public final class PonderCompat implements PonderBridge {
  public PonderCompat() {
    PonderIndex.addPlugin(new SamplePonderPlugin());
  }

  @Override
  public List<Choice> components() {
    return PonderIndex.getSceneAccess().getRegisteredEntries().stream()
        .map(Map.Entry::getKey)
        .distinct()
        .sorted()
        .map(
            id ->
                new Choice(
                    id,
                    BuiltInRegistries.ITEM.containsKey(id)
                        ? BuiltInRegistries.ITEM.get(id).getDescription().getString()
                        : id.toString()))
        .toList();
  }

  @Override
  public List<Choice> scenes(ResourceLocation component) {
    return PonderIndex.getSceneAccess().compile(component).stream()
        .map(s -> new Choice(s.getId(), s.getTitle()))
        .toList();
  }

  private static PonderScene compile(MediaSpec spec) {
    List<PonderScene> scenes = PonderIndex.getSceneAccess().compile(spec.resource());
    if (spec.scene() == null) throw new IllegalArgumentException("Select a specific scene");
    return scenes.stream()
        .filter(scene -> scene.getId().equals(spec.scene()))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Scene not registered: " + spec.scene()));
  }

  @Override
  public Scene create(MediaSpec spec) {
    return new Embedded(spec, compile(spec));
  }

  @Override
  public boolean keyDown() {
    return PonderKeybinds.PONDER.isDown();
  }

  @Override
  public String keyName() {
    return PonderKeybinds.PONDER.message().getString();
  }

  private static final class Embedded extends PonderUI implements Scene {
    private final MediaSpec spec;

    private Embedded(MediaSpec spec, PonderScene scene) {
      super(new ArrayList<>(List.of(scene)));
      this.spec = spec;
      init(Minecraft.getInstance(), 480, 320);
      scene.begin();
      var base = scene.getBaseWorldSection();
      base.set(scene.getSceneBuildingUtil().select().everywhere());
      base.setVisible(true);
      base.forceApplyFade(1);
      base.queueRedraw();
    }

    @Override
    protected void init() {}

    @Override
    public void render(
        GuiGraphics graphics, int x, int y, int w, int h, int mx, int my, float partial) {
      float scale = Math.min(w / 480f, h / 320f);
      float ox = x + (w - 480 * scale) / 2, oy = y + (h - 320 * scale) / 2;
      graphics.pose().pushPose();
      try {
        graphics.pose().translate(ox, oy, 0);
        // Native Ponder offsets projection/pose depth by an unscaled 800. Preserve Z so they
        // cancel.
        graphics.pose().scale(scale, scale, 1);
        renderScene(graphics, (int) ((mx - ox) / scale), (int) ((my - oy) / scale), 0, partial);
        getActiveScene().renderOverlay(this, graphics, partial);
      } finally {
        graphics.pose().popPose();
      }
    }

    @Override
    public void tick() {
      ponderTicks++;
      getActiveScene().tick();
    }

    @Override
    public void play() {
      getActiveScene().begin();
    }

    @Override
    public boolean finished() {
      return getActiveScene().isFinished();
    }

    @Override
    public void openNative() {
      var mc = Minecraft.getInstance();
      var returnTo = mc.screen;
      mc.setScreen(new NativeScene(compile(spec), returnTo));
    }
  }

  private static final class NativeScene extends PonderUI {
    private final Screen returnTo;

    private NativeScene(PonderScene scene, Screen returnTo) {
      super(new ArrayList<>(List.of(scene)));
      this.returnTo = returnTo;
    }

    @Override
    protected void init() {
      super.init();
      if (backTrack != null) backTrack.withCallback(this::onClose);
    }

    @Override
    public void onClose() {
      Minecraft.getInstance().setScreen(returnTo);
      MediaView.returnedFromNative();
    }
  }
}
