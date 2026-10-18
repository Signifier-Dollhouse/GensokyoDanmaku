# 弹幕运行时迁移复查（2026-10-18）

本次对应五项实机反馈，工程仓库为 gensokyo-danmaku，包名为 vibe.liteming.gensokyodanmaku。

## 确认的缺陷与修改

1. **撞墙 discard 的消除同步**：虚拟弹幕生成包原先在 tick 之后发出，首 tick 碰撞可能先消除后生成；消除包使用实体 tracking 玩家，生成包使用区块观看者。改为先发待生成弹幕，再执行 tick，消除包匹配生成接收范围；不发送已失效的新弹幕。激光的 isValid 现在检查 erased，避免服务端标记消除后仍继续驻留。
2. **玩家对普通敌对怪物的伤害**：迁移把 YoukaiEntity 类型分支扩大成 LivingEntity，普通怪物因手动模式/会话限制被拒绝。现在普通敌对怪物与已有会话目标可正常进入命中判定，普通怪物不会仅因被玩家射中就被当作 STG 主机建会话；保留友军、战败与 weak 保护。PvP 分支移到通用生物分支之前，避免被遮蔽。
3. **自动 Bomb**：旧 GD 方法只减一个原始 Bomb 单位，完全没有施放符卡。恢复主手、副手、背包顺序选卡，排除非符、冷却、不可用和支付不起的卡；普通符卡优先，Bomb 耗尽才考虑 Last Spell。由符卡支付路由扣费，成功后发送激活动画。novice 无可施放符卡时仍按 miss 结算；classic 不自动施放。
4. **模式默认值**：源码初始值、未知值回退均为 novice。只读检查到的两份测试玩家存档也为 NOVICE_AUTO_BOMB，没有强制改写存档或覆盖用户选择的 classic。
5. **beaten 空实现**：原注册项是匿名空 MobEffect。接入真实效果：最大生命属性限制、玩家施法中断、weak/飞行/疾跑限制、剩余时间 >=600 tick 强制爬行，最后不足600 tick 恢复行走；治疗缩短持续时间，效果结束清理限制。普通 Mob 停止 AI 和施法，保留重力，恢复时还原原有 noAI。倒地几何回退仅注入模型 setupRotations，不变更物理尺寸、阴影或名牌；未增加第三方模型动画。

命中触发 Bomb/战败会重入清弹：holder 改用可承受清除的遍历，并将被清除的服务端弹幕对象设为失效，避免当前弹幕继续运行 trail。

## 验证边界

- `gradlew.bat jar` 验证受影响 Java 源码和打包；未改本地化，不运行语言生成或完整旧测试集。
- `python tools/check_virtual_danmaku_lifecycle.py` 编译实际 VirtualDanmakuHolder，用伪世界/传输适配器验证：首 tick 生成/消除顺序、命中回调重入 Bomb 清除、服务端对象失效、回调中新生又丢弃的弹幕不复活。此检查不模拟实际网络和渲染。
- 仍需整合包实测：撞墙消失与 continue 穿墙的差异、普通敌对怪物实际掉血、novice 自动符卡支付/施放、classic 扣 life、多人旁观一致性、beaten 姿态/治疗/到期恢复。编译与伪传输检查不代表这些实机项已通过。

## 后续实机失败反馈：无伤害与 discard 残留

用户在上一包仍复现这两项，之前的检查不足以证明修复完成。15:34 启动后的整合包日志在 15:35 起连续报告 `ClientDanmakuCache.erase` 对不存在的 ID 调用 `markErased`，导致空指针。

- **漏迁移服务端实体 tick 包装**：`SimplifiedEntity.baseTick` 不推进年龄。GD 的 holder 只调用 `tick()`，客户端缓存却先 `setOldPosAndRot()`、再 `++tickCount`、最后 `tick()`。服务端年龄因此一直为零，按年龄计算的 Rect/Formula 轨迹、寿命和激光有效阶段与客户端分离，看到的弹幕位置不能代表服务端碰撞位置。holder 现在采用相同包装顺序。
- **客户端消除没有同步清理渲染列表**：依赖缓存只查 map 后设 erased，缺少不存在 ID 的保护，且渲染直接遍历 all。自有 `ClientDanmakuCacheMixin` 在消除入口同时移除 map 与 all、标记 erased，并取消原方法；已经过期或重复消除的 ID 安全忽略。仅在客户端加载，不修改依赖源码。
- 扩展 `tools/check_virtual_danmaku_lifecycle.py`：编译真实 holder 与消除 mixin 方法，以适配器验证年龄、旧位置快照、按年龄运动/到期、激光有效窗口，以及立即移除、重复/未知 ID 消除不影响其他弹幕。之前只检查传输顺序，未覆盖年龄，是明确的验证缺口。该检查不启动 Mixin 转换器或游戏，不能证明实际注入、碰撞伤害、网络或渲染已实机通过。

这次交付仍需完整重启后验证玩家符卡对普通敌对怪物掉血、撞墙 discard 立即消失以及 continue 继续飞行；不能将编译和适配器检查写成这些实机项通过。

## 编辑器方块场地、激光与作者元数据

- 方块场地的配置、尺寸、拖动手柄拾取和碰撞计算已迁入，但 `OrthographicViewport.renderMarkers` 没有绘制其边界。恢复读取同一碰撞 AABB 的十二条边和手柄十字，同时显示真实的施法者/实体目标边界。正交与透视视图共用此渲染方法。透视模式此前被注释的 model-view 保存/清空/恢复也按 1.21 JOML API 接回。
- 实际运行激光的默认碰墙 `hit_behavior_block=discard/expire` 被误写成删除整条激光，和现有编辑器及上游的截断语义不同。改为保持光束、截断到墙，discard 抑制到期动作，expire 的到期动作只执行一次；回调内显式 discard/expire 仍删除整条激光，显式 continue 仍穿墙。这是可以导致碰墙光束在达到渲染年龄前即被清掉的确定缺陷，尚不能断言是用户所测符卡不可见的唯一原因。
- 新增 `LaserProjectionToClient`：每个 holder 每 tick 将发生变化的激光墙面距离合成一包，接收者与生成包一致；静止不变的截断不重复发包，离开墙面同步清除截断。客户端仅应用服务端投影，不执行命中回调；失效/不存在的缓存 ID 不复活。
- 补齐激光 `setupLength`、光束起点的半身高偏移与静态粗细序列化，恢复客户端 spawn 后尺寸刷新；明确传入的零预备/展开/收尾时间也会生效。编辑器使用同一激光实体并保留独立预览碰撞处理。动态粗细表达式、YSM 弹体和 mover 初始化仍应独立继续核查，不能由本补丁推断已完整迁移。
- `mod_authors` 改为 `liteming`，包名沿用 `vibe.liteming.gensokyodanmaku`，不改上游源码版权声明。
- `tools/check_runtime_laser.py` 编译实际运行时激光类，使用碰撞适配器验证默认截断与显式删除/穿透的区别、到期动作单次执行、投影脏标记和清除。此检查不启动游戏、渲染器或网络。实际显示、拖动与具体玩家符卡仍需整合包验证。

## 配置消费路径与激光平滑补迁移

本轮针对帧伤、客户端激光平滑和此前声明但未接线的弹幕渲染参数，不代表整个迁移仓库已经完成实机验收。

| 配置/行为 | 本轮实际消费路径 |
| --- | --- |
| `COMMON.invulFrameForDanmaku` | GD 运行时实体的伤害策略。启用时按 `hurtTime` 拒绝重复弹幕伤害，关闭时允许普通生物连续受到弹幕伤害；玩家、妖怪始终保留保护，玩家 STG 资源结算仍先走 GrazeCapability。移除依赖默认五 tick 拦截对 GD 符卡的覆盖；不清空其他伤害来源的计时器。 |
| `CLIENT.selfDanmakuFading`, `farDanmakuFading`, `fadingStart`, `fadingEnd` | GD 自有运行时子弹渲染器，从 GD 客户端能力读取无敌/weak/符卡状态。渐隐区间相等、倒置和近距离均保持有限数值，不产生负透明度。 |
| `CLIENT.laserRenderAdditive`, `laserRenderInverted`, `laserTransparency` | GD 圆柱/铅笔激光批量渲染类型。通过自有 mixin 在 API 默认 LaserItem 建立渲染类型时替换其默认类型，不改依赖源码，不覆写扩展物品自己的渲染实现。 |
| `CLIENT.adaptiveProjectileMesh`, `laserCylinderBaseSegments` | 普通 `laser` 恢复圆柱网格；自适应基于光束半径，不把长光束当成粗光束；开关两种状态均使用配置的基数。 |
| `CLIENT.giantSphereBaseSegments`, `giantSphereBaseRings` | 恢复 `moon`、`giant_yinyang` 球面几何与深度预绘制；自适应两种状态均读取配置基数；完全透明的球体不提交深度，避免隐形遮挡。 |
| 激光平滑 | mover 的旋转结果直接成为实体当前方向，取消继承的 0.2 tick 阻尼；客户端在前后 tick 的方向向量之间插值，处理 ±180° 环绕；移除宽度重复乘 scale。 |

- `GDMBullets` 使用 API 的 DanmakuBullet 扩展接口登记两个球面弹种，包含 16 色物品、模型和双语名称；Codec、编辑器单选/调色板输入和实际预览均可读取。非 billboard 弹体恢复 EXP 能力统计，未知 provider 保守处理；这会使此前漏判的 Butterfly、Card、Dagger 也按几何能力计入 EXP。
- 客户端在 setup 时预热所有 API 与 GD 渲染类型后建立固定批量队列，避免新增弹种首次出现时才创建 holder。GD 渐隐值为零时修正 API 把零当作“不处理渐隐”的行为。
- 新增窄范围 `organizeLang` 任务，仅编译两个语言组织器类；中文从分片生成，再生成 GD 命名空间副本及兼容别名。把此前只存在于 GD 扁平语言包的六项文本带回分片，防止下次生成丢失。
- 本轮未引入上游 Oculus 专用 DECAL 适配，也未恢复巨大弹体内部的全屏纹理遮罩；球面几何与配置消费不等于这两项表现迁移完成。更广范围的动态粗细、任意颜色动画与 YSM 弹体同步仍沿用前节的待核查结论。

验证：`compileJava`、`organizeLang`、`jar` 通过；三组脚本通过：`check_danmaku_config.py`（真实伤害策略和网格/渐隐数学，使用实体适配器）、`check_runtime_laser.py`（另增方向环绕和取消阻尼）、`check_virtual_danmaku_lifecycle.py`。检查 jar 内的 mixin 类、32 个物品模型/纹理、双语键和作者元数据。以上没有启动游戏或 Mixin 转换器，不能替代整合包内的伤害、平滑观感、Shader 和多人联机验证。
