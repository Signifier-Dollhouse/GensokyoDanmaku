# 魔法阵颜色迁移复查

## 原因

对照 `Youkai-Homecoming-hd-stable` 当前源码，GD 的 `SpellComponent` 颜色解析、
ARGB 顶点输出和透明度乘法与迁移前一致；player_stg、rumia、ex_rumia 的内置颜色相同，
魔法阵纹理 SHA256 相同。

迁移前的 `SpellRenderState` 使用读取颜色的 `POSITION_COLOR_TEX_SHADER`。
GD 原先调用 FastProjectileAPI 3.1.0 的同名工具；该版本使用
`POSITION_TEX_COLOR` 顶点格式，却选择了忽略顶点颜色的 `POSITION_TEX_SHADER`。
因此笔画的 RGB 染色、ARGB 透明度，以及依赖顶点 alpha 的 life/资源淡出没有正确传递到片元。
该问题不需要添加光晕或更改颜色配置。

## 修复与范围

新增 GD 自有 `SpellRenderState`，采用 1.21.1 的 `GameRenderer.getPositionTexColorShader`，
与 `POSITION_TEX_COLOR` 格式匹配。保留原有普通半透明混合、纹理、剔除和深度策略。
按纹理缓存 RenderType，避免每帧创建同类状态。

世界魔法阵、符卡进度圈、ShooterRenderer 和 OrthographicViewport 使用同一路径；
移除了 SpellSnapshotRenderer 中未使用的旧 import。未修改依赖源码或 jar。

既有配置差异：GD 的 player_stg 资源子圈开关为 true，当前 YH 源文件为 false；
这影响子圈是否出现，不是本次颜色失效的原因，本次没有改动该开关。

## 验证

`gradlew.bat jar --daemon` 通过；静态确认 GD 不再引用依赖的 `SpellRenderState`。
未运行实机渲染验证。重启后应检查 player_stg 的蓝色主圈、金黄色 power 圈、紫色 points 圈，
以及编辑器预览中自定义笔画颜色和透明度。
