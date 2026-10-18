# Curtain 假人召唤与 L2Core 配置同步兼容

## 日志证据

整合包 `1.21.1-NeoForge_21.1.259前瞻` 的 2026-10-18 16:41:53 至 16:43:00 日志，多个假人名称均出现相同链路：

```
NetworkRegistry.checkPacket
ServerCommonPacketListenerImpl.send
PacketDistributor.sendToPlayer
PacketHandler.toClientPlayer
PacketHandlerWithConfig.onDatapackSync:33
SchedulerHandler.onDatapackSync
PlayerList.placeNewPlayer
EntityPlayerMPFake.createFakePlayer:71
PlayerCommand.spawn:293
```

异常为 `Payload l2core:syncpacket may not be sent to the client!`。
当前共享 L2Core 版本是 `3.0.8+16`，日志显示其从 Gensokyo Legacy 的嵌套依赖加载；并非 GD 独有的一份 L2Core 实例。

Curtain `1.3.2+build.314` 的 FakeClientConnection 不存在真实客户端，也未进行 NeoForge 通道协商。服务端发包入口先校验通道，尚未到达假连接自己的包丢弃路径就抛出异常。

核对已安装 Curtain 字节码：`createFakePlayer` 捕获创建过程中的 Exception，输出异常文本并返回 null；`PlayerCommand.spawn` 对 null 统一输出“玩家不存在／online mode”提示。因此本次该提示不能作为需要关闭在线验证的依据。

## 补丁范围

GD 的公共 mixin 在 `ServerCommonPacketListenerImpl.send(Packet, PacketSendListener)` 入口，仅对 Curtain FakeClientConnection 及其子类提前丢弃非 minecraft 命名空间的客户端自定义 payload。

- 不修改 L2Core、L2Serial、Curtain 源码或依赖 jar。
- 不硬依赖 Curtain 类；用连接类型的名称和继承链识别，并按 Class 缓存结果。
- 覆盖登录配置同步、reload 广播和之后的模组状态/弹幕跟踪包；只处理送给假连接的那份包，不影响广播的真实接收者。
- 原版包（包括 minecraft 自定义 payload）与真实客户端路径保留；不关闭 NeoForge 校验，也不吞掉真实客户端的网络错误。
- 不修改假人的服务端实体、战斗资源、碰撞、仇恨或会话参与逻辑。

## 验证

`python tools/check_curtain_fake_connection.py` 编译真实注入类，以适配器验证假连接、子类、重复同步、原版包、真实已协商客户端和真实缺失通道客户端。检查不启动 Mixin 转换器或游戏，不代表整合包召唤已实机通过。

部署后需完整重启，先重试 `/player Notch spawn`。若异常仍存在，应读取新的第一条异常，而不是根据后续 online mode 提示判断原因。确实找不到任意测试名称的档案时，再由用户选择 Curtain 的 `allowSpawningOfflinePlayers` 规则；本补丁不更改该规则或服务器认证配置。

假人可用于服务端目标、伤害与资源逻辑测试；两个独立客户端的 HUD、渲染与收包一致性仍需真实客户端测试。

## 后续：`/player Steve use` 无魔法阵与激光

最新日志中 Steve 已于 16:50:47 正常进入游戏，没有再次出现 `l2core:syncpacket` 异常。
16:51:40 保存的 Steve 玩家数据（UUID `8667ba71-b85a-4004-af54-457a9734eed7`）显示：

- 主手为完成态 `gensokyo_danmaku:dynamic_spell`，绑定 `youkaishomecoming:dream_seal`；创造模式，9999 级。
- `spellPermissionOverride=-1`、`spellPermissionLevel=1`，并非符卡 OP 权限。经验与创造模式不会提升符卡节点权限。
- `playerSpellActive=true`、`trackedDanmakuCombat=true`，说明存在施法/战斗激活状态；不能由此证明已发射或已经客户端渲染。
- 当前存档的 `dream_seal.json` 发射 `fire_laser`；该节点属于 `EXPERIMENTAL_FIRE`，默认要求权限 3，基础权限 1 会在运行时跳过该节点。

魔法阵另有独立同步缺陷：核对 L2Core `3.0.8+16` 源码与实际 jar 字节码，
`PlayerCapToClient.handle(Player)` 没有使用包的 `playerID`，而 `ClientSyncHandler.parse` 始终解码到
`Proxy.getClientPlayer()`。这会把其他玩家的 GD 战斗状态写入观察者本地玩家，远端玩家没有渲染所需的状态。
该缺陷同样影响真实多人，并非 Curtain 特有，也不是跳过发往假连接的数据包导致。

GD 的客户端 `GrazeCapabilitySyncMixin` 仅接管 `gensokyo_danmaku:stg_data`，按包的 UUID 找到客户端世界中的玩家，
保留原来的字段过滤器后解码。目标已离开/未跟踪时丢弃，禁止回退写入本地玩家；其他 attachment 仍走原处理器。
没有修改 L2Core 源码/jar，也没有更改符卡权限规则或玩家存档。

验证：`python tools/check_graze_tracking_sync.py` 编译真实接收实现，检查两玩家双向同步、自己与他人的状态隔离、
TRACK 字段过滤器、丢失目标和其他 attachment；不运行 Mixin 转换器或真实网络。

实机复测步骤：完整重启，召唤 Steve 并放入上述完成态符卡，先查询 `/yhspell permission Steve`；
用于完整节点测试可显式授予 `/yhspell permission Steve 4`，再执行 `/player Steve use`。
测试后可用 `/yhspell permission Steve reset` 恢复自动权限。实际魔法阵与激光仍需重启后的实机确认。
