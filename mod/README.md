# Arrogant Craft Modes

本模组按世界切换整合包模式，客户端与服务端均需安装同一版本。运行环境为 Minecraft 1.21.1、NeoForge 21.1.251、Java 21、Curios 9.5.1。FTB Quests 的任务书入口由整合包单独提供。

## 玩家操作

主菜单的“默认模式”只为还没有模式记录的本地世界设置初始值，包括首次安装本模组时打开的旧存档。未设置时使用经典模式。已有记录的世界保持原选择，联机时以服务器为准。

- `/acmode` 或 `/acmode status` 查询当前世界的模式。
- `/acmode casual` 切换到休闲模式，降低战斗难度，简化配方，开放低成本专属材料与戒指。
- `/acmode classic` 切换到经典模式，恢复标准战斗参数与原有配方。
- `/acmode expert` 切换到专家模式，提高战斗难度，开放进阶配方、高成本专属材料与戒指。

切换需要单人世界主人身份或 2 级指令权限。单人主人无需打开作弊。所有玩家都可以查询。切换影响当前世界的全部维度与所有玩家，原有物品保留，其他模式的戒指失效。

切换时由服务器直接调用数据包重载，保留其他已启用包的相对顺序。大型整合包可能短暂停顿，等待完成提示即可。无需再输入 `/reload`。如果切换失败，模组会尝试恢复原来的数据包列表。如果连恢复也失败，按聊天提示检查 `logs/latest.log`，修复有问题的数据包后重启世界或服务器。

## 存档与设置

- `config/arrogant_modes/default-mode.txt` 保存默认值。专用服务器也可在首次启动前写入该文件。
- `<世界目录>/data/arrogant_modes.txt` 保存这个世界的模式，优先于默认值。请随世界一起备份。
- 文件均使用 UTF-8 纯文本，内容为一行 `casual`、`classic` 或 `expert`。运行中请使用指令切换。遇到损坏的设置，模组会提示检查日志，可用指令重新保存。

## 本地构建

先用启动器安装并启动一次 Minecraft 1.21.1 + NeoForge 21.1.251。准备 JDK 21，将 `JAVA_HOME` 指向 JDK。构建读取启动器安装目录中的游戏库、NeoForge 和 Curios，不会把这些第三方文件打入成品。

在本目录运行下方 PowerShell 命令。将示例路径改成本机路径，`mcVersion` 使用 `versions` 下的实际版本文件夹名。

```powershell
.\gradlew.bat build "-PmcHome=D:\Minecraft\.minecraft" "-PmcVersion=1" "-PcuriosJar=D:\Minecraft\.minecraft\versions\1\mods\curios-neoforge-9.5.1+1.21.1.jar"
```

Linux 和 macOS 可使用 `sh ./gradlew` 配合当地安装路径。Curios 文件在 `versions/<mcVersion>/mods` 且名称与示例相同时，可以省略 `-PcuriosJar`。已缓存 Gradle 8.8 时可加 `--offline`。编译器与运行 Gradle 的 JVM 不同，可用 `-PjavacPath` 指定支持 `--release 21` 的 `javac`。

`build` 自动运行 `modeChecks`，检查模式存取、损坏文件、不同世界之间的隔离、第三方数据包保留、重复切换和缺包处理。成品输出到 `build/libs/arrogant-modes-1.0.0.jar`。

## 发布检查

构建成功后，把新 JAR 复制到仓库的 `pack/mods/`，移走旧版。回到仓库根目录运行 `python tools/check_release.py`（Python 3.10 及以上），核对 JAR、资源文件、每档 50 条有效配方、物品翻译、戒指标签和任务按钮。若本机构建目录仍在，脚本也会检查成品是否与本次构建完全一致。

在独立测试世界中按[验收步骤](../docs/ftbquests.md)切换，确认选档存储、物品加成和服务器实际加载的配方符合[数值说明](../docs/recipes.md)。联机时确保客户端与服务端更新到同一版。
