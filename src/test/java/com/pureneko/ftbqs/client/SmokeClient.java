// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.pureneko.ftbqs.FTBQS;
import com.pureneko.ftbqs.client.widget.MediaChapterImageButton;
import com.pureneko.ftbqs.client.widget.MediaDescriptionWidget;
import com.pureneko.ftbqs.media.MediaSpec;
import dev.ftb.mods.ftblibrary.client.gui.widget.Panel;
import dev.ftb.mods.ftblibrary.client.gui.widget.Widget;
import dev.ftb.mods.ftbquests.client.ClientQuestFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Opt-in development harness. Not included in production jars. Uses a separate local test server.
 */
@Mod(value = FTBQS.ID, dist = Dist.CLIENT)
public final class SmokeClient {
  private static NativeImage lastFrame;
  private int stage, ticks;
  private long started = System.currentTimeMillis();
  private Gallery gallery;
  private boolean done;
  private String profile;
  private ClientTemplates.Entry beforeReload;
  private PonderBridge originalBridge;
  private MediaView bookMedia;
  private Screen bookParent;
  private DescriptionToolbarCheck toolbarCheck;
  private int normalInputBorder;

  public SmokeClient() {
    if (Boolean.getBoolean("ftbqs.smokeTest")) NeoForge.EVENT_BUS.addListener(this::tick);
  }

  private void tick(ClientTickEvent.Post event) {
    if (done) return;
    var mc = Minecraft.getInstance();
    if (mc.getMainRenderTarget().width < 100 || mc.getMainRenderTarget().height < 100) {
      started = System.currentTimeMillis();
      return;
    }
    if (mc.level != null)
      Screenshot.takeScreenshot(
          mc.getMainRenderTarget(),
          image -> {
            if (image.getWidth() < 100 || image.getHeight() < 100) {
              image.close();
              return;
            }
            if (lastFrame != null) lastFrame.close();
            lastFrame = image;
          });
    try {
      if (System.currentTimeMillis() - started > 240000)
        throw new IllegalStateException("Client smoke timed out at stage " + stage);
      if (stage == 0
          && mc.screen instanceof TitleScreen
          && mc.getOverlay() == null
          && ++ticks > 40) {
        profile = ClientSetup.ponder == null ? "without-ponder" : "with-ponder";
        ConnectScreen.startConnecting(
            mc.screen,
            mc,
            ServerAddress.parseString("127.0.0.1:25597"),
            new ServerData("FTBQS local test", "127.0.0.1:25597", ServerData.Type.OTHER),
            false,
            null);
        stage = 1;
        ticks = 0;
      } else if (stage == 1
          && mc.level != null
          && mc.player != null
          && ClientQuestFile.exists()
          && ++ticks > 40) {
        var id = Identifier.parse("ftbqs_example:sample_house");
        var entry = ClientTemplates.get(id);
        ClientTemplates.catalogIds();
        if (entry.nbt == null || !ClientTemplates.catalogComplete()) return;
        require(entry.error.isEmpty(), "server template decode");
        require(
            mc.getResourceManager()
                .getResource(Identifier.parse("ftbqs_example:structure/sample_house.nbt"))
                .isEmpty(),
            "template is server-only");
        require(ClientTemplates.catalogIds().contains(id), "server-only catalog entry");
        var view = new StructureView(entry.nbt);
        require(view.missingBlocks == 0, "vanilla sample block palette");
        if (mc.player.isDeadOrDying()) {
          mc.player.respawn();
          ticks = 0;
          return;
        }
        mc.getConnection().sendCommand("gamemode creative");
        var book = ClientQuestFile.openGui();
        var chapter = ClientQuestFile.getInstance().getChapter(0x71B51A2C00000001L);
        require(chapter != null, "imported sample chapter");
        book.selectChapter(chapter);
        stage = 2;
        ticks = 0;
      } else if (stage == 2 && ++ticks > 60) {
        var book = ClientQuestFile.getInstance().getQuestScreen().orElseThrow();
        require(
            widgets(book.questPanel).stream()
                    .filter(MediaChapterImageButton.class::isInstance)
                    .count()
                == 2,
            "canvas widget redirection");
        shot("canvas-" + profile);
        book.viewQuest(ClientQuestFile.getInstance().getQuest(0x71B51A2C00000004L));
        stage = 3;
        ticks = 0;
      } else if (stage == 3 && ++ticks > 60) {
        var book = ClientQuestFile.getInstance().getQuestScreen().orElseThrow();
        shot("description-" + profile);
        FTBQS.LOGGER.info("SMOKE description raw {}", book.getViewedQuest().getRawDescription());
        FTBQS.LOGGER.info(
            "SMOKE description parsed {}",
            book.getViewedQuest().getDescription().stream()
                .map(c -> c.getContents().getClass().getName() + ":" + c.getString())
                .toList());
        FTBQS.LOGGER.info(
            "SMOKE description widgets {}",
            widgets(book.viewQuestPanel).stream().map(w -> w.getClass().getName()).toList());
        require(
            widgets(book.viewQuestPanel).stream()
                    .filter(MediaDescriptionWidget.class::isInstance)
                    .count()
                == 2,
            "description widget redirection");
        MediaActions.editCanvas(
            (dev.ftb.mods.ftbquests.quest.ChapterImage)
                ClientQuestFile.getInstance().getBase(0x71B51A2C00000002L));
        stage = 4;
        ticks = 0;
      } else if (stage == 4 && ++ticks > 60) {
        require(
            currentEditor().getTheme() == dev.ftb.mods.ftbquests.client.gui.FTBQuestsTheme.INSTANCE,
            "native quest-book editor theme");
        shot("editor-" + profile);
        normalInputBorder = inputPixel("titleField", false);
        require(
            normalInputBorder != inputPixel("titleField", true),
            "input border visible without focus");
        editorField("titleField").setFocused(true);
        stage = 43;
        ticks = 0;
      } else if (stage == 43 && ++ticks > 5) {
        require(
            inputPixel("titleField", false) != normalInputBorder,
            "focused input border is highlighted");
        shot("editor-focused-" + profile);
        saveEditor("中文结构展示");
        stage = 40;
        ticks = 0;
      } else if (stage == 40 && ++ticks > 40) {
        var image =
            (dev.ftb.mods.ftbquests.quest.ChapterImage)
                ClientQuestFile.getInstance().getBase(0x71B51A2C00000002L);
        require(
            ((com.pureneko.ftbqs.media.MediaIcon) image.getImage()).spec().title().equals("中文结构展示"),
            "canvas metadata saved and synced");
        var book = ClientQuestFile.getInstance().getQuestScreen().orElseThrow();
        book.viewQuest(ClientQuestFile.getInstance().getQuest(0x71B51A2C00000004L));
        var widget =
            (MediaDescriptionWidget)
                widgets(book.viewQuestPanel).stream()
                    .filter(MediaDescriptionWidget.class::isInstance)
                    .findFirst()
                    .orElseThrow();
        MediaActions.editDescription(book.viewQuestPanel, 1, widget.getComponent());
        stage = 41;
        ticks = 0;
      } else if (stage == 41 && ++ticks > 20) {
        saveEditor("描述里的结构");
        stage = 42;
        ticks = 0;
      } else if (stage == 42 && ++ticks > 40) {
        var quest = ClientQuestFile.getInstance().getQuest(0x71B51A2C00000004L);
        require(
            quest.getRawDescription().get(1).contains("ftbqs:v1:"),
            "description saves encoded metadata");
        var component =
            (dev.ftb.mods.ftblibrary.client.util.ImageComponent)
                quest.getDescription().get(1).getContents();
        require(
            ((com.pureneko.ftbqs.media.MediaIcon) component.getImage())
                .spec()
                .title()
                .equals("描述里的结构"),
            "description Unicode title round trip");
        toolbarCheck = new DescriptionToolbarCheck(SmokeClient::shot);
        toolbarCheck.open();
        stage = 60;
        ticks = 0;
      } else if (stage == 60 && toolbarCheck.tick()) {
        if (ClientSetup.ponder != null) {
          MediaActions.editor(MediaSpec.defaults(MediaSpec.Kind.PONDER), result -> {});
          stage = 50;
          ticks = 0;
        } else showGallery();
      } else if (stage == 50 && ++ticks > 20) {
        var editor = currentEditor();
        require(
            editorField("scene").getText().equals("ftbqs:sample_house"),
            "opening editor preserves scene ID");
        shot("ponder-editor-items");
        var select = MediaEditorScreen.class.getDeclaredMethod("selectResource", Identifier.class);
        select.setAccessible(true);
        select.invoke(editor, Identifier.parse("minecraft:oak_planks"));
        require(
            editorField("scene").getText().equals("ftbqs:sample_house"),
            "same item preserves scene ID");
        select.invoke(editor, Identifier.parse("minecraft:stone"));
        require(editorField("scene").getText().isEmpty(), "new item clears scene ID");
        require(
            editorValue("preview") == null && editorValue("current") == null,
            "new item discards old preview immediately");
        require(
            !(Boolean) editorValue("saveEnabled"), "new item disables saving until scene selected");
        editorField("scene").setText("ftbqs:sample_house");
        editorField("resource").setText("minecraft:oak_planks");
        require(
            editorField("scene").getText().isEmpty(), "manual resource edit also clears scene ID");
        editorField("scene").setText("ftbqs:sample_house");
        stage = 51;
        ticks = 0;
      } else if (stage == 51 && ++ticks > 20) {
        require((Boolean) editorValue("saveEnabled"), "choosing new scene enables saving");
        require(editorValue("preview") != null, "choosing new scene restores preview");
        currentEditor().initGui();
        require(
            editorField("scene").getText().equals("ftbqs:sample_house"),
            "native widget rebuild preserves draft scene");
        stage = 52;
        ticks = 0;
      } else if (stage == 52 && ++ticks > 10) {
        shot("ponder-editor-scenes");
        currentEditor().onBack();
        showGallery();
      } else if (stage == 5 && ++ticks > 40) {
        shot("previews-" + profile);
        if (ClientSetup.ponder != null) {
          require(gallery.ponder.press(true, false), "inline play action");
          stage = 6;
          ticks = 0;
        } else startReload();
      } else if (stage == 6 && ++ticks > 65) {
        var field = MediaView.class.getDeclaredField("ponder");
        field.setAccessible(true);
        var scene = (PonderBridge.Scene) field.get(gallery.ponder);
        require(scene != null && !scene.finished(), "scene is animating");
        shot("playing-with-ponder");
        holdPonderKey();
        gallery.forceHover = true;
        stage = 7;
        ticks = 0;
      } else if (stage == 7 && ++ticks > 40) {
        require(mc.screen.getClass().getName().contains("NativeScene"), "native scene screen");
        shot("native-ponder");
        ClientSetup.ponder = originalBridge;
        gallery.forceHover = false;
        mc.screen.onClose();
        require(mc.screen == gallery, "returned to same parent screen");
        var paused = MediaView.class.getDeclaredField("paused");
        paused.setAccessible(true);
        require(!paused.getBoolean(gallery.ponder), "inline playback resumes after native return");
        var book = ClientQuestFile.openGui();
        book.selectChapter(ClientQuestFile.getInstance().getChapter(0x71B51A2C00000001L));
        stage = 10;
        ticks = 0;
      } else if (stage == 10 && ++ticks > 40) {
        var book = ClientQuestFile.getInstance().getQuestScreen().orElseThrow();
        var field = MediaChapterImageButton.class.getDeclaredField("media");
        field.setAccessible(true);
        for (var widget : widgets(book.questPanel))
          if (widget instanceof MediaChapterImageButton button) {
            var media = (MediaView) field.get(button);
            if (media.spec.kind() == MediaSpec.Kind.PONDER) bookMedia = media;
          }
        require(bookMedia != null && bookMedia.press(true, false), "real canvas scene play");
        bookParent = mc.screen;
        holdPonderKey();
        var hold = MediaView.class.getDeclaredField("holdTicks");
        hold.setAccessible(true);
        hold.setInt(bookMedia, 19);
        bookMedia.tick(true);
        stage = 11;
        ticks = 0;
      } else if (stage == 11 && ++ticks > 30) {
        require(
            mc.screen.getClass().getName().contains("NativeScene"),
            "real canvas opens native scene");
        ClientSetup.ponder = originalBridge;
        mc.screen.onClose();
        require(mc.screen == bookParent, "returned to same FTB screen wrapper");
        var book = ClientQuestFile.getInstance().getQuestScreen().orElseThrow();
        var field = MediaChapterImageButton.class.getDeclaredField("media");
        field.setAccessible(true);
        boolean preserved = false;
        for (var widget : widgets(book.questPanel))
          if (widget instanceof MediaChapterImageButton button && field.get(button) == bookMedia)
            preserved = true;
        require(preserved, "FTB rebuild preserves inline scene controller");
        stage = 12;
        ticks = 0;
      } else if (stage == 12 && ++ticks > 20) {
        shot("returned-to-book");
        startReload();
      } else if (stage == 8) {
        var entry = ClientTemplates.get(Identifier.parse("ftbqs_example:sample_house"));
        if (entry == beforeReload || entry.nbt == null) return;
        stage = 9;
        ticks = 0;
      } else if (stage == 9) {
        var missing = ClientTemplates.get(Identifier.parse("ftbqs_example:absent"));
        var large = ClientTemplates.get(Identifier.parse("ftbqs_example:over_limit"));
        var chunked = ClientTemplates.get(Identifier.parse("ftbqs_example:chunked"));
        if (missing.error.equals("loading") || large.error.equals("loading") || chunked.nbt == null)
          return;
        require(missing.error.equals("not_found"), "missing structure response");
        require(large.error.equals("volume_limit"), "server dimension limit");
        require(
            chunked.nbt.getStringOr("ftbqs_validation_noise", "").length() == 50000,
            "multi-chunk assembly");
        complete();
      }
    } catch (Throwable error) {
      done = true;
      FTBQS.LOGGER.error("FTBQS_SMOKE_FAIL stage=" + stage, error);
      report("FAIL stage=" + stage + "\n" + error);
      mc.stop();
    }
  }

  private void complete() {
    done = true;
    report(
        "PASS "
            + profile
            + "\n"
            + "server-only data, catalog, static render, canvas, description, editor, Unicode"
            + " editing/save/sync, datapack reload, missing/over-limit replies, multi-chunk"
            + " transfer, native FTB editor, persistent/focused input outlines, description toolbar"
            + " insert/undo/accept/cancel"
            + (ClientSetup.ponder == null
                ? ", optional-mod fallback"
                : ", item/scene reset and same-item preservation, widget rebuild, symbol-only play,"
                    + " embedded play, overlays, native scene, return"));
    FTBQS.LOGGER.info("FTBQS_SMOKE_PASS {}", profile);
    Minecraft.getInstance().stop();
  }

  private void startReload() {
    beforeReload = ClientTemplates.get(Identifier.parse("ftbqs_example:sample_house"));
    Minecraft.getInstance().getConnection().sendCommand("reload");
    stage = 8;
    ticks = 0;
  }

  private void holdPonderKey() {
    originalBridge = ClientSetup.ponder;
    ClientSetup.ponder =
        new PonderBridge() {
          public List<Choice> components() {
            return originalBridge.components();
          }

          public List<Choice> scenes(Identifier id) {
            return originalBridge.scenes(id);
          }

          public Scene create(MediaSpec spec) {
            return originalBridge.create(spec);
          }

          public boolean keyDown() {
            return true;
          }

          public String keyName() {
            return originalBridge.keyName();
          }
        };
  }

  private static void require(boolean condition, String message) {
    if (!condition) throw new IllegalStateException(message);
  }

  private static void saveEditor(String title) throws Exception {
    var editor = currentEditor();
    editorField("titleField").setText(title);
    var method = MediaEditorScreen.class.getDeclaredMethod("save");
    method.setAccessible(true);
    method.invoke(editor);
  }

  private void showGallery() {
    gallery = new Gallery();
    Minecraft.getInstance().setScreen(gallery);
    stage = 5;
    ticks = 0;
  }

  private static MediaEditorScreen currentEditor() {
    return (MediaEditorScreen)
        ((dev.ftb.mods.ftblibrary.client.gui.widget.ScreenWrapper) Minecraft.getInstance().screen)
            .getGui();
  }

  private static Object editorValue(String name) throws Exception {
    var field = MediaEditorScreen.class.getDeclaredField(name);
    field.setAccessible(true);
    return field.get(currentEditor());
  }

  private static dev.ftb.mods.ftblibrary.client.gui.widget.TextBox editorField(String name)
      throws Exception {
    return (dev.ftb.mods.ftblibrary.client.gui.widget.TextBox) editorValue(name);
  }

  private static int inputPixel(String name, boolean inside) throws Exception {
    var box = editorField(name);
    var mc = Minecraft.getInstance();
    double scale = mc.getWindow().getGuiScale();
    if (lastFrame == null) throw new IllegalStateException("No GPU frame available");
    return lastFrame.getPixel(
        (int) ((box.getX() + 3) * scale), (int) ((box.getY() + (inside ? 2 : 0)) * scale));
  }

  private static List<Widget> widgets(Panel panel) {
    List<Widget> result = new ArrayList<>();
    for (Widget w : panel.getWidgets()) {
      result.add(w);
      if (w instanceof Panel p) result.addAll(widgets(p));
    }
    return result;
  }

  private static Path output() {
    return Minecraft.getInstance()
        .gameDirectory
        .toPath()
        .toAbsolutePath()
        .resolve("../../../../outputs/validation/1.0.0/26.1.2-neoforge")
        .normalize();
  }

  private void report(String text) {
    try {
      Files.createDirectories(output());
      Files.writeString(output().resolve("smoke-" + profile + ".txt"), text);
    } catch (Exception e) {
      FTBQS.LOGGER.error("Cannot save smoke report", e);
    }
  }

  private static void shot(String name) throws Exception {
    Files.createDirectories(output());
    Screenshot.takeScreenshot(
        Minecraft.getInstance().getMainRenderTarget(),
        image -> {
          try (image) {
            image.writeToFile(output().resolve(name + ".png"));
          } catch (Exception e) {
            FTBQS.LOGGER.error("Screenshot failed", e);
          }
        });
  }

  private static final class Gallery extends Screen {
    private boolean forceHover;
    private final MediaView structure = new MediaView(MediaSpec.defaults(MediaSpec.Kind.STRUCTURE));
    private final MediaView ponder = new MediaView(MediaSpec.defaults(MediaSpec.Kind.PONDER));

    Gallery() {
      super(Component.literal("FTBQS rendering validation"));
    }

    @Override
    public void tick() {
      structure.tick(false);
      ponder.tick(forceHover);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
      g.fill(0, 0, width, height, 0xff15232b);
      g.centeredText(font, title, width / 2, 20, 0xffd7f7ec);
      int w = width / 2 - 24, h = Math.min(height - 100, w * 3 / 4);
      structure.draw(g, 16, 56, w, h, mx, my, partial);
      ponder.draw(g, width / 2 + 8, 56, w, h, mx, my, partial);
      g.text(font, "Structure / water / block entity", 16, height - 30, 0xff80dbc3);
      g.text(font, "Ponder / subtitles / input prompts", width / 2 + 8, height - 30, 0xff80dbc3);
    }

    @Override
    public void removed() {
      structure.close();
      ponder.close();
    }

    @Override
    public boolean isPauseScreen() {
      return false;
    }
  }
}
