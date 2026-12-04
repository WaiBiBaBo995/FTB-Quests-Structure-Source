// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.compat.ponder;

import net.createmod.ponder.api.client.registration.PonderPlugin;
import net.createmod.ponder.api.client.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.client.scene.SceneBuilder;
import net.createmod.ponder.api.client.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

/** A small, original demonstration, available without Create. */
final class SamplePonderPlugin implements PonderPlugin {
  @Override
  public String getModId() {
    return "ftbqs";
  }

  @Override
  public void registerScenes(PonderSceneRegistrationHelper<Identifier> helper) {
    helper
        .forComponents(Identifier.withDefaultNamespace("oak_planks"))
        .addStoryBoard("sample_house", SamplePonderPlugin::sample);
  }

  private static void sample(SceneBuilder scene, SceneBuildingUtil util) {
    scene.title("sample_house", "A structure in your quest book");
    scene.configureBasePlate(0, 0, 7);
    scene.showBasePlate();
    scene.idle(15);
    scene.world().showSection(util.select().fromTo(0, 1, 0, 6, 5, 6), Direction.DOWN);
    scene.idle(25);
    scene
        .overlay()
        .showText(70)
        .text("Embed structures and teaching scenes directly in FTB Quests.")
        .pointAt(util.vector().of(3, 3, 3))
        .placeNearTarget();
    scene.idle(80);
    scene.rotateCameraY(90);
    scene.idle(30);
    scene.markAsFinished();
  }
}
