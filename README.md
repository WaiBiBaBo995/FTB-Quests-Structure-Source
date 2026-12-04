# FTB Quests : Structures

English · [简体中文](README.zh-CN.md)

[![License: Apache-2.0](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

Show interactive 3D previews of server datapack structures in FTB Quests chapter canvases and quest descriptions. With Ponder installed, you can also embed playable tutorials in the quest book.

![Structure and Ponder previews in an FTB Quests chapter](validation/1.0.0/26.1.2-neoforge/canvas-with-ponder.png)

## Choose a Minecraft version

This branch builds **26.1.2 NeoForge**. Each branch contains its own Gradle project and examples.

| Minecraft | Loader | JDK | Source branch |
| --- | --- | --- | --- |
| 1.21.1 | NeoForge | 21 | [`main`][main] |
| 1.20.1 | Forge | 17 | [`forge-1.20.1`][forge] |
| 26.1.2 | NeoForge | 25 | [`neoforge-26.1.2`][neo] |

## Install

Install the matching mod JAR and the required FTB dependencies on both the client and the server. To enable Ponder scenes, install the matching Ponder and its dependencies according to Ponder's network requirements. Ponder 1.0.69, for example, requires both sides for its network channel.

The table lists the versions used to build and verify release **1.0.0**.

| Dependency | 1.21.1 NeoForge | 1.20.1 Forge | 26.1.2 NeoForge |
| --- | --- | --- | --- |
| Loader | 21.1.248 | 47.4.28 | 26.1.2.130 |
| FTB Quests | 2101.1.39 | 2001.4.22 | 26.1.2.10 |
| FTB Library | 2101.1.40 | 2001.2.9 | 26.1.2.12 |
| FTB Teams | 2101.1.12 | 2001.3.2 | 26.1.2.5 |
| Architectury | 13.0.11 | 9.2.14 | — |
| Ponder (optional) | 1.0.69 | 1.0.92 | 1.0.52+mc26.1.2 |
| Flywheel (with Ponder) | 1.0.0-9 | 1.0.4 | 1.0.6-mc26.1-7 |
| Catnip (with Ponder) | Included in Ponder | Included in Ponder | 1.0.52+mc26.1.2 |

The mixins target the listed FTB versions. On Forge 1.20.1, the addon uses standalone Ponder, the API also used by Create 6. Create is optional, and the Ponder API embedded in Create 0.5 is outside the supported versions. The Forge port loads Ponder's bundled common mixin configuration when needed. The 26.1.2 port handles Catnip 1.0.52 configuration initialization and command argument serialization.

## Add a structure or Ponder scene

1. Enable FTB Quests edit mode.
2. Right-click an empty part of a chapter canvas and select **Add structure** or **Add Ponder scene**. In a quest description, use the buttons next to **Add Image** at the top of the editor.
3. Search the server's structure list or enter a template ID. For Ponder, choose the associated item first, then pick a scene. Changing the item clears the previous scene and preview.
4. Set the hover title, dimensions, initial angle, zoom, and background. Background colors use eight-digit `AARRGGBB` hexadecimal. Use `00000000` for transparency.
5. Confirm the description draft to save the media. FTB's undo and cancel controls work as usual. To revisit an entry, use **Edit** from the chapter media's right-click menu or double-click the media in the description editor.

| Media | Controls |
| --- | --- |
| Structure | **Alt + drag** to rotate and **Alt + scroll** to zoom. Plain drag and scroll keep their FTB behavior. Your preview angle and zoom are temporary. |
| Ponder | Click **▶** to play, pause, or replay. The scene scripts control the camera and play subtitles, prompts, and sounds. |
| Native Ponder | Hover and hold your bound Ponder key (default **W**). Returning preserves the quest book position and inline progress. Closing the book resets playback. |

One inline scene plays at a time. It pauses when scrolled out of view.

## Supply a server datapack

Save a compressed `.nbt` template with a structure block and place it in the server's datapack.

| Minecraft | Example path | Template ID |
| --- | --- | --- |
| 1.21.1 / 26.1.2 | `data/my_pack/structure/buildings/house.nbt` | `my_pack:buildings/house` |
| 1.20.1 | `data/my_pack/structures/buildings/house.nbt` | `my_pack:buildings/house` |

The server lists templates in the active datapack stack and sends them to clients on demand. Duplicate IDs follow datapack priority. Running `/reload` invalidates the catalog and template cache for connected clients.

Previews render the static appearance of blocks, fluids, and block entities. They use the first palette in multi-palette templates and skip ordinary entities. Machines and redstone remain static.

### Try the included examples

- Use `ftbqs:sample_house` to preview the built-in structure.
- For the built-in Ponder example, choose item `minecraft:oak_planks` and scene `ftbqs:sample_house`.
- Copy [the example pack](examples/datapack) into your world's `datapacks` folder. Select `ftbqs_example:sample_house` in the editor.
- Copy the chapter and language files from [the quest example](examples/quests) into `config/ftbquests/quests`, preserving the folder layout. Back up your quest book, import once to avoid duplicate IDs, then reload the quest configuration or restart.

Copy the chapter JSON5 and its language file. The example's `data.json5` and `chapter_groups.json5` initialize a fresh demo quest book. Keep the existing global files when adding this chapter to an established book.

## Write description tags

Select **Copy description tag** in the media editor, then paste the tag on its own line in the quest description. You can also write it by hand.

```text
{image:ftbqs:structure/my_pack:buildings/house?title=House width:240 height:180 align:center fit:true}
{image:ftbqs:ponder/minecraft:oak_planks?scene=ftbqs:sample_house;title=Sample%20house width:300 height:200 align:center fit:true}
```

A Ponder tag takes an associated item ID and a scene ID. The editor lists the scenes available in your installation. The template ID used internally by a Ponder scene is a separate value.

URL-encode titles, for example `title=%E5%B0%8F%E5%B1%8B`. Separate parameters with a semicolon and omit spaces between them. FTB treats `&` as a formatting character. Optional parameters include `yaw`, `pitch`, `zoom`, and `background`. The outer FTB image tag controls size and alignment. The editor stores versioned `ftbqs:v1:` metadata using Base64URL.

## Configure preview limits

| Setting in `config/ftbqs-common.toml` | Default |
| --- | --- |
| Maximum side length | 128 blocks |
| Maximum bounding volume | 262,144 blocks |
| Maximum block entries per template | 65,536 |
| Maximum compressed NBT size | 2 MiB |
| Client template cache | 32 entries |

Both sides validate templates. Update the client and server settings together, then restart. Transfers use chunks, and decoding applies an additional memory limit.

Unavailable templates, missing Ponder scenes, and invalid NBT display a placeholder with a reason. Unknown blocks appear as magenta glass. For blocks that depend on neighboring blocks, ticking, or special renderers, check the preview in the target modpack. Renderer failures fall back to a placeholder and are recorded in the log.

## Build from source

From the root of this branch, use **JDK 25** and the included Gradle Wrapper.

```sh
./gradlew build
```

On Windows, run `.\gradlew.bat build`. The regular mod JAR and its `-sources.jar` are written to `build/libs/`. Install the regular JAR when testing the mod in Minecraft. Third-party mods are installed separately.

Use `runClient` or `runServer` for development, and add `-PwithPonder` to enable Ponder in the development runtime. The `test` task covers media metadata and template validation. `-PsmokeTest` enables the development-only client test harness.

**Mod ID** `ftbqs` · **Java package** `com.pureneko.ftbqs`

[Validation report](https://github.com/WaiBiBaBo995/FTB-Quests-Structure-Source/blob/main/VALIDATION.md) · [Changelog](CHANGELOG.md) · [Apache-2.0 license](LICENSE) · [Copyright notice](NOTICE)

[main]: https://github.com/WaiBiBaBo995/FTB-Quests-Structure-Source/tree/main
[forge]: https://github.com/WaiBiBaBo995/FTB-Quests-Structure-Source/tree/forge-1.20.1
[neo]: https://github.com/WaiBiBaBo995/FTB-Quests-Structure-Source/tree/neoforge-26.1.2
