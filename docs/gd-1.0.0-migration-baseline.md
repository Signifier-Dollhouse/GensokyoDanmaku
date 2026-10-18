# GD 1.0.0 迁移基线

版本：`1.0.0+1.21.1`。目标：Minecraft 1.21.1 / NeoForge。作者：liteming。
Java 命名空间：`vibe.liteming.gensokyodanmaku`；模组 ID：`gensokyo_danmaku`。

这是独立化迁移的源码归档基线。认证和编辑器保留；市场保留为 EXP 内容；移除运行时 AI 符卡制作及 LLMCore 依赖。早期拆分提案与本说明不一致时，以此范围和当前代码为准。

## 本次归档

- 新命名空间下的运行时、编辑器、认证、市场、战斗能力与兼容接口，以及相应资源和本地化。
- Shift+F 战斗模式、服务端资源结算、自动 Bomb、novice 默认模式、HUD、内置魔法阵与 beaten 状态/表现修复。
- 任意实体符卡绑定及仇恨目标驱动；虚拟弹幕年龄推进、生成/清除次序和客户端渲染缓存清理。
- 玩家弹幕伤害与碰撞钩子、激光墙面截断同步、激光方向插值、帧伤和渲染配置接线。
- 编辑器方块场地、运行时激光预览、球面弹种与 EXP 能力统计。
- 中文分片生成任务、Java 21 构建与无需启动游戏的窄范围回归脚本。

## 验证证据与范围

当前实现此前已通过 `compileJava`、`organizeLang`、`jar`，以及：

```
python tools/check_danmaku_config.py
python tools/check_runtime_laser.py
python tools/check_virtual_danmaku_lifecycle.py
python tools/check_curtain_fake_connection.py
python tools/check_graze_tracking_sync.py
python tools/check_spell_progress_circle.py
```

这些脚本使用适配器运行真实目标类，未启动 Minecraft、Mixin 转换器或真实多人连接。构建与脚本通过不等于完整整合包验收通过。具体修复证据和未验证范围见 [运行时复查记录](2026-10-18-runtime-migration-recheck.md)。

已部署的 jar SHA-256：`518775B9A3DBB6A9B692AFD0327628E01A529545C05E5832981134C137C00850`。此值识别已部署文件，不承诺不同构建环境生成逐字节相同的 zip。

## 基线追加修复

- Curtain 假连接跳过不具备握手通道的模组自定义包；GD 玩家状态按所属玩家 UUID 路由。
- 魔法阵恢复顶点染色和透明度；玩家与认证恢复血量、时长和阶段槽位。
- 根据实际 billboard 变换修正读条顺时针方向和白色血量条深度层叠；适配器捕获真实渲染顶点验证，尚未经实机 GPU 画面验收。

## 后续范围

- `/yhspell set` 任意实体的血量/时长魔法阵投影仍未接通；玩家与认证槽位修复不代表这一链路已完成。
- 水面与半透明弹幕/激光的绘制顺序、深度写入和水下染色仍需改进；当前提交没有包含讨论中的新水面合成方案。
- GD 负责弹幕与激光本体；光晕等额外特效计划交给独立的 Photon 模组。
- Oculus 专用适配、巨大弹体内部纹理遮罩，以及动态粗细、颜色动画和 YSM 弹体同步仍按复查记录继续核查。

源码仓库：`Signifier-Dollhouse/GensokyoDanmaku`。源码提交与推送不代表发布、打标签或完整实机验收。
