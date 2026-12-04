// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.compat.ponder;

import com.pureneko.ftbqs.client.MediaView;
import com.pureneko.ftbqs.client.PonderBridge;
import com.pureneko.ftbqs.media.MediaSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.createmod.ponder.api.client.PonderIndex;
import net.createmod.ponder.api.client.scene.PonderScene;
import net.createmod.ponder.impl.client.PonderKeybinds;
import net.createmod.ponder.impl.client.gui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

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
                        ? BuiltInRegistries.ITEM
                            .getValue(id)
                            .getDefaultInstance()
                            .getHoverName()
                            .getString()
                        : id.toString()))
        .toList();
  }

  @Override
  public List<Choice> scenes(Identifier component) {
    return PonderIndex.getSceneAccess().compile(component).stream()
        .map(s -> new Choice(s.getSceneId(), s.getTitle()))
        .toList();
  }

  private static PonderScene compile(MediaSpec spec) {
    List<PonderScene> scenes = PonderIndex.getSceneAccess().compile(spec.resource());
    if (spec.scene() == null) throw new IllegalArgumentException("Select a specific scene");
    return scenes.stream()
        .filter(scene -> scene.getSceneId().equals(spec.scene()))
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
      init(480, 320);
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
        GuiGraphicsExtractor graphics, int x, int y, int w, int h, int mx, int my, float partial) {
      float scale = Math.min(w / 480f, h / 320f);
      float ox = x + (w - 480 * scale) / 2, oy = y + (h - 320 * scale) / 2;
      graphics.pose().pushMatrix();
      try {
        graphics.pose().translate(ox, oy);
        graphics.pose().scale(scale, scale);
        graphics.submitPictureInPictureRenderState(
            new EmbeddedPonderRenderer.State(
                new org.joml.Matrix3x2f(graphics.pose()),
                graphics.peekScissorStack(),
                getActiveScene(),
                partial));
        getActiveScene().getTransform().updateScreenParams(480, 320, 0, 1);
        getActiveScene().renderOverlay(this, graphics, partial);
      } finally {
        graphics.pose().popMatrix();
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
