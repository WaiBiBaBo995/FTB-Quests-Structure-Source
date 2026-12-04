# FTB Quests : Structures

[English](README.md) · 简体中文

[![许可证 Apache-2.0](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

在 FTB Quests 的章节画布和任务描述中预览服务端数据包中的三维结构。安装 Ponder 后，还可以在任务书里嵌入并播放思索场景。

![FTB Quests 章节中的结构预览和思索场景](validation/1.0.0/26.1.2-neoforge/canvas-with-ponder.png)

## 选择 Minecraft 版本

当前分支面向 **26.1.2 NeoForge**。每个分支都提供独立的 Gradle 工程和对应版本的示例。

| Minecraft | 加载器 | JDK | 源码分支 |
| --- | --- | --- | --- |
| 1.21.1 | NeoForge | 21 | [`main`][main] |
| 1.20.1 | Forge | 17 | [`forge-1.20.1`][forge] |
| 26.1.2 | NeoForge | 25 | [`neoforge-26.1.2`][neo] |

## 安装

客户端和服务端都需要安装对应版本的模组 JAR 及 FTB 依赖。需要展示思索场景时，请按 Ponder 的网络要求安装匹配版本及其依赖。例如 Ponder 1.0.69 的网络通道要求两端都安装。

下表列出 **1.0.0** 构建与验证使用的版本。

| 依赖 | 1.21.1 NeoForge | 1.20.1 Forge | 26.1.2 NeoForge |
| --- | --- | --- | --- |
| 加载器 | 21.1.248 | 47.4.28 | 26.1.2.130 |
| FTB Quests | 2101.1.39 | 2001.4.22 | 26.1.2.10 |
| FTB Library | 2101.1.40 | 2001.2.9 | 26.1.2.12 |
| FTB Teams | 2101.1.12 | 2001.3.2 | 26.1.2.5 |
| Architectury | 13.0.11 | 9.2.14 | — |
| Ponder（可选） | 1.0.69 | 1.0.92 | 1.0.52+mc26.1.2 |
| Flywheel（随 Ponder 安装） | 1.0.0-9 | 1.0.4 | 1.0.6-mc26.1-7 |
| Catnip（随 Ponder 安装） | Ponder 自带 | Ponder 自带 | 1.0.52+mc26.1.2 |

Mixin 以上表的 FTB 版本为验证目标。1.20.1 Forge 联动使用 Create 6 也采用的独立 Ponder 接口，Create 可选。Create 0.5 内置的旧版接口不在兼容范围内。Forge 版会在需要时补载 Ponder 自带的通用 Mixin 配置。26.1.2 版包含 Catnip 1.0.52 配置初始值和命令参数序列化的兼容处理。

## 添加结构或思索场景

1. 开启 FTB Quests 编辑模式。
2. 在章节画布空白处右键，选择 **添加结构** 或 **添加思索场景**。在任务描述中，使用编辑器顶部图片按钮旁的快捷入口。
3. 搜索服务端模板列表，或直接输入结构 ID。添加思索时，先选关联物品，再选场景。更换物品会清空原场景和预览。
4. 设置悬停标题、宽高、初始角度、缩放和背景。背景色使用八位 `AARRGGBB` 十六进制，`00000000` 表示透明。
5. 确认描述草稿后保存，仍可使用 FTB 的撤销和取消。修改已有媒体时，可在章节画布里右键选择 **编辑**，或在描述编辑器里双击媒体。

| 媒体 | 操作 |
| --- | --- |
| 结构 | **Alt + 拖动**旋转，**Alt + 滚轮**缩放。普通拖动和滚轮沿用 FTB 行为，临时调整的角度和缩放不会写回配置。 |
| 思索 | 点击 **▶** 播放、暂停或重播。场景脚本控制镜头，并播放字幕、提示和音效。 |
| 原生思索界面 | 悬停并长按实际绑定的 Ponder 键（默认 **W**）。返回任务书时会保留位置和内嵌播放进度。关闭任务书会重置播放。 |

同一时刻只播放一个内嵌场景。场景滚出可见区域时暂停。

## 提供服务端数据包

用结构方块保存压缩的 `.nbt` 模板，并将文件放入服务端数据包。

| Minecraft | 示例路径 | 模板 ID |
| --- | --- | --- |
| 1.21.1 / 26.1.2 | `data/my_pack/structure/buildings/house.nbt` | `my_pack:buildings/house` |
| 1.20.1 | `data/my_pack/structures/buildings/house.nbt` | `my_pack:buildings/house` |

服务端列出当前生效的模板，按需发送给客户端。同 ID 的模板遵循数据包优先级。执行 `/reload` 会使在线客户端的模板和列表缓存失效。

预览显示方块、流体和方块实体的静态外观。多调色板模板使用第一组调色板，普通实体不会显示，机器和红石保持静止。

### 试用附带示例

- **内置结构** `ftbqs:sample_house`。
- **内置思索** 关联物品为 `minecraft:oak_planks`，场景为 `ftbqs:sample_house`。
- **服务端数据包** 将[示例数据包](examples/datapack)复制到世界存档的 `datapacks` 目录，然后在编辑器中选择 `ftbqs_example:sample_house`。
- **任务章节** 将[示例任务](examples/quests)的章节和语言文件按原目录结构复制到 `config/ftbquests/quests`。导入前备份任务书，同一示例只导入一次，以免 ID 重复。然后重载任务配置或重启。

复制章节 JSON5 及其语言文件。示例中的 `data.json5` 和 `chapter_groups.json5` 用于初始化全新的演示任务书。向现有任务书导入章节时，使用原有的全局配置文件。

## 编写描述标记

在媒体编辑器中选择 **复制描述标记**，粘贴到任务描述的独立一行。也可以手写。

```text
{image:ftbqs:structure/my_pack:buildings/house?title=House width:240 height:180 align:center fit:true}
{image:ftbqs:ponder/minecraft:oak_planks?scene=ftbqs:sample_house;title=Sample%20house width:300 height:200 align:center fit:true}
```

思索标记使用关联物品 ID 和场景 ID。编辑器会列出当前安装中可用的场景。Ponder 场景内部引用的结构模板另有自己的 ID。

标题使用 URL 编码，例如 `title=%E5%B0%8F%E5%B1%8B`。多个参数用分号分隔，分隔符两侧不加空格。FTB 会把 `&` 解析为文本格式符。可选参数包括 `yaw`、`pitch`、`zoom` 和 `background`，宽高与对齐由外层 FTB 图片标记控制。编辑器以 Base64URL 保存带版本号的 `ftbqs:v1:` 媒体元数据。

## 调整预览上限

| `config/ftbqs-common.toml` 设置 | 默认值 |
| --- | --- |
| 最大边长 | 128 方块 |
| 最大包围体积 | 262,144 方块 |
| 单个模板的最大方块条目数 | 65,536 |
| 最大压缩 NBT 大小 | 2 MiB |
| 客户端模板缓存 | 32 条 |

两端都会校验模板。调整上限时，请同时修改客户端与服务端设置并重启。模板分块传输，解码另有内存上限。

模板或思索场景缺失、NBT 无效时，界面会显示占位框和原因。未知方块以品红玻璃标记。依赖邻居、运行状态或特殊渲染器的方块，请在目标整合包中检查预览。渲染失败会写入日志，界面降级显示占位内容。

## 从源码构建

在当前分支的仓库根目录下使用 **JDK 25** 和自带的 Gradle Wrapper。

```sh
./gradlew build
```

Windows 下运行 `.\gradlew.bat build`。普通模组 JAR 和 `-sources.jar` 源码附件都输出到 `build/libs/`。在游戏里测试时安装普通 JAR，第三方模组单独安装。

开发时可运行 `runClient` 或 `runServer`，添加 `-PwithPonder` 可在开发环境中启用 Ponder。`test` 测试媒体元数据与模板校验，`-PsmokeTest` 启用仅供开发使用的客户端测试程序。

**Mod ID** `ftbqs` · **Java 包名** `com.pureneko.ftbqs`

[验证记录](https://github.com/WaiBiBaBo995/FTB-Quests-Structure-Source/blob/main/VALIDATION.md) · [更新记录](CHANGELOG.md) · [Apache-2.0 许可证](LICENSE) · [版权声明](NOTICE)

[main]: https://github.com/WaiBiBaBo995/FTB-Quests-Structure-Source/tree/main
[forge]: https://github.com/WaiBiBaBo995/FTB-Quests-Structure-Source/tree/forge-1.20.1
[neo]: https://github.com/WaiBiBaBo995/FTB-Quests-Structure-Source/tree/neoforge-26.1.2
