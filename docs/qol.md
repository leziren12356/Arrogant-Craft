# 辅助、性能与美观模组

这组增量适用于 Minecraft 1.21.1、NeoForge 21.1.251、Java 21。单人游戏或联机客户端使用客户端包，包含 15 个模组和两份简中语言文件。独立服务端使用其中 6 个共用模组。两包都需要现有整合包的基础模组。

![临时世界里的框架斜坡、灯带和高生命值显示](images/qol-factory.png)

## 在游戏里怎么用

### 辅助操作

- [Controlling](https://modrinth.com/mod/controlling) 和前置 [Searchables](https://modrinth.com/mod/searchables) 在按键设置中提供搜索和冲突筛选。找不到机器操作键时可以先搜模组名。
- [Client Sort](https://modrinth.com/mod/clientsort) 给背包和兼容的容器增加整理按钮。某些模组容器有自己的排序逻辑，优先用容器自带按钮。
- [Crafting Tweaks](https://modrinth.com/mod/crafting-tweaks) 可以旋转工作台外圈、均分材料和收回合成格中的物品。
- [FindMe](https://modrinth.com/mod/findme) 支持在背包或 JEI 中悬停物品后按 `Y`，定位附近存有该物品的容器。默认搜索半径为 8 格。
- [Extreme Sound Muffler](https://modrinth.com/mod/extreme_sound_muffler) 可从背包的喇叭按钮打开。站在生产线旁，从「最近」中试听并调低特定声音。用「区域锚点」可以让降噪只在工厂附近生效。

![声音管理的简中界面](images/qol-muffler.png)

### 性能

- [Embeddium](https://modrinth.com/mod/embeddium) 负责区块渲染。安装前检查是否已有 Sodium 或其他替换区块渲染器的模组。Sodium 与 Embeddium 不能同时安装。
- [ImmediatelyFast](https://modrinth.com/mod/immediatelyfast) 优化界面、文字、地图等渲染。若某个界面出现绘制异常，可先排查它的 HUD 批处理设置。
- [ModernFix](https://modrinth.com/mod/modernfix) 补充启动、内存和兼容性修复，沿用默认设置。保留原有 FerriteCore。
- [Clumps](https://modrinth.com/mod/clumps) 合并附近经验球，用于刷怪塔等容易积攒经验球的区域。

### 界面与建筑

- [Colorful Hearts](https://modrinth.com/mod/colorful-hearts) 用颜色区分多层生命值，适合佩戴高生命值饰品的角色。截图中的测试玩家有 100 点最大生命值。
- [Chat Heads](https://modrinth.com/mod/chat-heads) 在玩家消息旁显示头像。
- [Ambient Environment](https://modrinth.com/mod/ambient-environment) 给草地、树叶和水面加上细微的色差。
- [FramedBlocks](https://modrinth.com/mod/framedblocks) 提供可覆面的框架、斜坡、台阶等形状，适合做厂房、管线外壳和魔法祭坛。
- [Simply Light](https://www.curseforge.com/minecraft/mc-mods/simply-light/files/6219029) 提供灯块、灯板和边灯，能为厂房通道和设备检修区照明。

## 选型依据

对照了三个 1.21.1 整合包的公开清单，按模组名归并版本差异。清单来自 [FTB Presents Direwolf20 1.21 的 1.25.0 版](https://api.feed-the-beast.com/v1/modpacks/public/modpack/126/100678)、[FTB Evolution 1.50.0](https://api.feed-the-beast.com/v1/modpacks/public/modpack/125/100684) 和 [Enigmatica 10 1.33.0](https://github.com/EnigmaticaModpacks/Enigmatica10/blob/master/MODLIST.md)。

三个包都包含 Controlling、Searchables、Crafting Tweaks、FindMe、Extreme Sound Muffler、ModernFix、Clumps、Colorful Hearts、FramedBlocks、Simply Light。另选五个模组补齐功能。

- Direwolf20 和 Enigmatica 10 使用 Embeddium。FTB Evolution 的清单采用 Sodium。这里选择通过当前实例测试的 Embeddium 1.0.15。
- 参考 Enigmatica 10 补入 Client Sort 和 Chat Heads。
- 参考 FTB Evolution 补入 ImmediatelyFast 和 Ambient Environment。

保留现有 JEI、Jade、Mouse Tweaks、AppleSkin、Xaero 地图和 FTB 任务系统。暂不叠加另一套物品查询、地图、光影或大型装饰变体库，避免重复快捷键和进一步增加 JEI 列表长度。

## 安装

仓库提供[版本、来源和 SHA-512 清单](../tools/qol-mods.json)。使用 Python 3.10 或更高版本在仓库根目录运行所需的一条命令。脚本会下载、核对文件并生成 ZIP。输出文件必须尚不存在。本地已有这些版本时，追加 `--local 模组目录` 可离线打包。

```shell
python tools/pack_qol.py Arrogant-Craft-QoL-Client.zip
python tools/pack_qol.py Arrogant-Craft-QoL-Server.zip --server
```

1. 关闭客户端或服务器，备份存档。确认实例已有 Balm、Architectury API、Cloth Config。简中补丁使用现有 KubeJS 的资源目录。
2. 检查同名模组及渲染器，避免重复版本。将客户端包中的 `mods/`、`kubejs/` 按原路径合并到实例。只装这一套增量无需再覆盖整份 `pack/`。
3. 联机时在独立服务器安装服务端包，包含 Crafting Tweaks、FindMe、ModernFix、Clumps、FramedBlocks 和 Simply Light。客户端包已包含这六个文件。
4. 重启游戏或服务端。快捷键沿用各模组默认值。FindMe 的 `Y` 也被小地图使用，数字键盘 0 和 1 与 Jade 有重合，背包中键可能与精妙背包排序重合。若实际触发冲突，在「选项 → 控制 → 按键绑定」中搜索对应功能再调整。

若决定移除 FramedBlocks 或 Simply Light，请在模组仍安装时先处理世界内的对应方块并备份。移除内容模组可能导致已放置的方块或物品丢失。

## 测试范围

在独立客户端加载原有 154 个模组、这 15 个新增模组、难度模组及 LootJS。测试覆盖主菜单、按键搜索、JEI、背包、世界渲染、声音管理简中界面、框架斜坡、灯块和单行高血量显示。另用 NeoForge 测试服务器加载 6 个共用模组与核心科技、魔法、任务前置，验证阶段奖励、Lootr 填箱和难度热切换。

Embeddium 会报告 CodeChickenLib 和 Fusion 修改了其部分渲染逻辑。测试场景中的方块和界面显示正常。离线环境下部分模组的联网检查失败，未影响本轮测试。未测试大型基地长期运行、所有机器界面或真实多人联机，也未进行前后帧率对比。
