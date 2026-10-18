---
name: neoforge-1-21-migration-danmaku
description: "NeoForge 1.21.1 模组迁移与弹幕/视口渲染排错实战指南与自检规范"
triggers:
  - "NeoForge 1.21 模组迁移"
  - "BufferBuilder was empty 崩溃"
  - "MC 1.21 ItemStack DataComponents 数据丢失"
  - "Screen 背景异常模糊失焦"
  - "Netty EncoderException system_chat 踢出"
  - "BEWLR 物品渲染器迁移"
---

# NeoForge 1.21.1 模组迁移与弹幕/视口系统避坑实战指南

本技能总结自从 Minecraft 1.20.1 (Forge/NeoForge) 迁移至 1.21.1 (NeoForge) 以及独立拆分子模组（gensokyo-danmaku）的实战调试与深度复盘经验。

---

## 1. 模组拆分与资源命名空间（Asset & Namespace 404）

### 踩坑现象
- 符卡、弹幕物品在背包中显示为紫黑缺失模型；
- 语言键未翻译（如按钮显示 gensokyo_danmaku.spell_editor.to_market）；
- 日志报错：
  - Unable to load model: gensokyo_danmaku:models/item/dynamic_spell: FileNotFoundException
  - Missing sound for event: gensokyo_danmaku:koishi_ring

### 根因分析
在模组从旧工程（如 youkaishomecoming）独立为新模组（如 gensokyo_danmaku）后，L2Registrate 等注册器自动使用新 mod_id 作为命名空间。若静态资源目录未建立 assets/<new_mod_id>/，MC 只会在新命名空间下查找模型、贴图、声音与语言文件，导致资源全部 404。

### 核心规程
1. 双命名空间共存策略：
   在 src/main/resources/assets 下同时保留 gensokyo_danmaku 与旧的 youkaishomecoming，包含相同的 textures/、sounds.json、particles/。
2. BEWLR 物品模型占位：
   自定义渲染物品必须显式包含 models/item/<item_name>.json：
   `json
   {
     "parent": "minecraft:builtin/entity"
   }
   `
3. 语言双向自动映射：
   语言文件中对 youkaishomecoming. 与 gensokyo_danmaku. 的相同键名做双向别名补全；在自定义语言加载器中遍历两个命名空间。
4. 构建防重复：
   在 build.gradle 中设置：
   `groovy
   tasks.named("processResources", ProcessResources) {
       duplicatesStrategy = DuplicatesStrategy.EXCLUDE
   }
   `

---

## 2. MC 1.21 Data Components 与 ItemStack 数据持久化

### 踩坑现象
- /yhspell give 指令给予的符卡在右键时无法施放，反而被当作空白白卡打开了新建界面；
- 物品的颜色（SpellColor）、持续时间（duration）、Rank、单次消耗等状态全部丢失。

### 致命陷阱（1.20.1 -> 1.21 最隐蔽 Bug）
在 1.20.5+ 中，ItemStack 移除了可变 NBT，引入不可变的 Data Components。
`java
// 错误示范：
public static CompoundTag getOrCreateTag(ItemStack stack) {
    CustomData data = stack.get(DataComponents.CUSTOM_DATA);
    return data != null ? data.copyTag() : new CompoundTag();
}
// 修改只作用在 copyTag() 的深拷贝副本上，修改后直接被垃圾回收，从未写回 stack！
getOrCreateTag(stack).putString("spell_id", id.toString());
`

### 正确范式
所有的写入与删除必须通过 CustomData.update 原子写回：
`java
public static void updateTag(ItemStack stack, Consumer<CompoundTag> action) {
    CustomData.update(DataComponents.CUSTOM_DATA, stack, action);
}

public static void setSpellId(ItemStack stack, ResourceLocation spellId) {
    updateTag(stack, tag -> tag.putString(TAG_SPELL_ID, spellId.toString()));
}

public static void setComplete(ItemStack stack, boolean complete) {
    updateTag(stack, tag -> {
        if (complete) tag.putBoolean(TAG_COMPLETE, true);
        else tag.remove(TAG_COMPLETE);
    });
}
`

---

## 3. MC 1.21 网络数据包序列化与 Component 严格校验

### 踩坑现象
退出编辑器时玩家被强制踢出，服务端崩溃日志：
`
Internal Exception: io.netty.handler.codec.EncoderException: Failed to encode packet clientbound/minecraft:system_chat
`

### 根因分析
旧版本中 Component.translatable(key, ...args) 允许传入任意对象（底层反射调用 toString()）。在 1.21 中，Mojang 的 ComponentSerialization 严格限制 translatable 参数只能是 Component、String、基本类型数字或布尔值。
直接传入 ResourceLocation 对象会导致网络包在 Netty 编码阶段序列化失败。

### 修复法则
任何传给 Component.translatable 的非基本对象，必须显式调用 .toString()：
`java
// 错误：
Component.translatable("spell.message.saved", id);
// 正确：
Component.translatable("spell.message.saved", id.toString());
`

---

## 4. 全屏 GUI 界面异常模糊失焦与图层覆盖抹黑

### 踩坑现象
1. 编辑器界面有严重失焦模糊滤镜（毛玻璃感），右侧和底部面板文字发虚发暗；
2. 修复模糊后，打开编辑器却发现除顶栏外全屏黑屏，视口与 Dock 面板完全不可见。

### 根因分析
1. 模糊着色器：MC 1.21 的 Screen.renderBackground 默认调用 renderBlurredBackground(partialTick)，启用游戏全屏高斯模糊 Shader。半透明面板（0xCC）会透出模糊的世界画面；
2. 抹黑覆盖：1.21 原版 Screen.render 的第一行即是 this.renderBackground。如果在 Screen 的 render() 中先绘制了 DockLayout，之后调用 super.render()，super.render 会再次调用 renderBackground，把刚绘制好的 Dock 面板彻底抹黑覆盖！

### 修复规范（全屏 IDE/工作台最佳实践）
`java
@Override
public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
    // 1. 重写为 No-op，阻断 super.render() 内部的二次绘制抹黑，并切断 1.21 blur shader
}

@Override
public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
    // 2. 在所有 DockLayout 渲染之前，显式填充纯色不透明底色
    guiGraphics.fill(0, 0, width, height, 0xFF14141E);

    // 3. 渲染视口与各面板
    if (dockLayout != null) {
        dockLayout.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    // 4. 渲染按钮和控件（此时 super.render 不会覆盖底色）
    super.render(guiGraphics, mouseX, mouseY, partialTick);
}
`
并将 Dock 面板背景由 0xCC 改为不透明实心色（如 0xFF1a1a2e）。

---

## 5. MC 1.21 BufferBuilder 空缓冲强校验（BufferBuilder was empty）

### 踩坑现象
在视口或编辑器中新建或选择未发射弹幕的动作时崩溃：
`
java.lang.IllegalStateException: BufferBuilder was empty
    at BufferBuilder.buildOrThrow(BufferBuilder.java:69)
    at OrthographicViewport.renderHighlightOverlay(OrthographicViewport.java:1145)
`

### 根因分析
在 1.21 中，Mojang 对 BufferBuilder.buildOrThrow() 增加了强校验。若调用了 tesselator.begin(...)，但没有任何顶点被添加（例如实体总数为 0 时跳过了循环），紧接着调用 buildOrThrow() 便会直接抛出 IllegalStateException。

### 修复准则
所有动态线条、标记点、边框渲染，必须在 tesselator.begin(...) 之前判断数据是否非空：
`java
// 正确：
int count = countEntities();
if (count <= 0) return; // 提前退出，绝不开启空的 BufferBuilder！

var builder = tesselator.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
// 添加顶点...
BufferUploader.drawWithShader(builder.buildOrThrow());
`

---

## 6. BEWLR (BlockEntityWithoutLevelRenderer) 3D 物品渲染器适配

### 1.21 核心变化
1. VertexConsumer 废除了 endVertex()，改用链式赋值；
2. 顶点的 normal 必须传入 PoseStack.Pose 矩阵或者在参数中提供；
3. 通过 Item.initializeClient 挂载 IClientItemExtensions.getCustomRenderer()。

`java
// 顶点格式：
builder.addVertex(mat, x, y, z)
       .setColor(r, g, b, a)
       .setUv(u, v)
       .setOverlay(OverlayTexture.NO_OVERLAY)
       .setLight(light)
       .setNormal(pose, nx, ny, nz);
`

---

## 7. 逻辑代理实体（Invisible Proxy Entity）必须注册 NothingRenderer

### 踩坑现象
在真实游戏世界中施放符卡瞬间游戏崩溃，报错日志：
`java.lang.NullPointerException: Cannot invoke EntityRenderer.shouldRender because entityrenderer is null`

### 根因分析
施放符卡时，服务端会生成逻辑代理实体 DanmakuProxyEntity 或 EntitySpellProxyEntity 并同步给客户端世界。
但在 Registrate 注册实体时，由于代理实体不需要渲染模型而遗漏了 .renderer(...) 注册。
当客户端 LevelRenderer.renderLevel 遍历场景中所有实体时，EntityRenderDispatcher.getRenderer(entity) 返回 null，紧接着调用 entityrenderer.shouldRender(...) 必定触发 NPE 崩溃。

### 修复规范
所有逻辑代理实体必须注册 NothingRenderer（shouldRender 恒为 false）：
```java
public class NothingRenderer<T extends Entity> extends EntityRenderer<T> {
    public NothingRenderer(EntityRendererProvider.Context ctx) { super(ctx); }
    @Override public boolean shouldRender(T e, Frustum f, double x, double y, double z) { return false; }
    @Override public ResourceLocation getTextureLocation(T e) { return null; }
}

DANMAKU_PROXY = GensokyoDanmaku.REGISTRATE
    .<DanmakuProxyEntity>entity("danmaku_proxy", DanmakuProxyEntity::new, MobCategory.MISC)
    .properties(e -> e.sized(0.1f, 0.1f).clientTrackingRange(10).updateInterval(2).noSave())
    .attributes(DanmakuProxyEntity::createAttributes)
    .renderer(() -> NothingRenderer::new)
    .register();
```

---

## 8. FastProjectileAPI 延迟渲染队列在自定义视口中的提交（Viewport Flush）

### 踩坑现象
在编辑器 Viewport 中发射动作运行正常，但 3D 视口内完全看不到发射出的弹幕实体。

### 根因分析
FastProjectileAPI 采用高性能批量延迟渲染架构。ItemBulletRenderer.render 并不会直接把弹幕顶点写入主 buffer，而是将实例写入 ProjectileRenderHelper.QUEUE 队列中。
在游戏主世界中，RenderLevelStageEvent 会自动调用 QUEUE.flush(buffer)。
但在自定义全屏 GUI 视口（OrthographicViewport）中，没有经过该事件总线。如果视口在遍历实体后没有手动调用 QUEUE.flush(buffer)，队列里的弹幕数据将永远不会提交绘制！

### 修复规范
在视口遍历完实体列表后，必须显式触发 FastProjectile 队列的 flush：
```java
for (Entity entity : scene.getHolder().getLocalEntities()) {
    renderEntity(dispatcher, entity, poseStack, buffer, partialTick);
}
// 显式提交 FastProjectile 队列中的弹幕
flushDanmakuQueue(buffer);
buffer.endBatch();
```


### 9. 粒子定义命名空间缺失与高频 NPE 异常狂刷日志导致的严重性能问题
- **崩溃特征**：
  `
  java.lang.NullPointerException: Cannot invoke List.size() because this.sprites is null
      at net.minecraft.client.particle.ParticleEngine.get
      at net.minecraft.client.particle.TextureSheetParticle.setSpriteFromAge
      at dev.xkmc.danmakuapi.content.particle.DanmakuPoofParticle.<init>
  `
- **根因分析**：
  在 Minecraft 中，使用 SpriteSet 的粒子依赖于 assets/<namespace>/particles/<particle_name>.json 来由 ParticleEngine 绑定帧纹理列表。
  当底层子模块（如 Jar-in-Jar 依赖的 danmaku_api）注册了 danmaku_api:danmaku_poof 粒子类型时，若主模组未在 assets/danmaku_api/particles/danmaku_poof.json 提供粒子定义，MC 将无法为该粒子绑定 SpriteSet（MutableSpriteSet.sprites == null）。
  一旦弹幕消散（poof），由于弹幕数量极大（单张符卡可达数千发），主线程网络同步任务（EraseDanmakuToClient）在数秒内会连续抛出上千次 NPE 并被 NeoForge 捕捉，每次都打印完整几十行堆栈，导致瞬间生成数十兆日志（本次分析中抛出 3038 次 NPE，写了 35MB 堆栈日志），I/O 阻塞严重拖垮 Render 线程，引发剧烈的掉帧假死。
- **解决方案**：
  在 src/main/resources/assets/danmaku_api/particles/ 下补齐 danmaku_poof.json（引用原版 minecraft:generic_0 ~ generic_7 纹理），确保跨模块命名空间粒子能够正常获取贴图，根除 NPE 和高频日志卡死。


### 10. GUI 编辑器视口与快照中 Billboard 弹幕未正对屏幕（呈倾斜椭圆状）
- **现象特征**：
  在 SpellPreviewScreen 编辑器视口中旋转或观察弹幕时，原本应当正对屏幕（Billboard）的圆形/米形弹幕出现空间倾斜，变成了被拉伸的斜向椭圆，没有面向观察者视角。
- **根因分析**：
  1. 弹幕渲染器 ItemBulletRenderer 在执行 DanmakuType.create 时，会通过 poseStack.mulPose(renderer.cameraOrientation()) 旋转弹幕使其面向摄像机。
  2. ItemBulletRenderer.cameraOrientation() 固定调用了 EntityRenderDispatcher.cameraOrientation()。在原版 Minecraft 中，该字段保存的是主世界玩家相机的朝向。
  3. 当在 GUI 视口（OrthographicViewport）中渲染时，PoseStack 上已经应用了视口相机的视图旋转矩阵 {view} = R_x(xRot) \cdot R_y(yRot)$。此时若 dispatcher.cameraOrientation() 仍为主世界相机的角度，Quad 上的最终变换就会叠加主世界相机的无关角度，导致法线脱离屏幕法向，呈现倾斜椭圆。
  4. 为使 Quad 在屏幕空间正对着观察者（{total} = R_{view} \cdot R_{billboard} = I$），cameraOrientation 必须等于视口相机旋转的逆旋转：
     Q_{billboard} = R_{view}^{-1} = Q_Y(-yRot) \cdot Q_X(-xRot)
- **解决方案**：
  1. 封装 CameraOrientationHelper，利用运行时反射动态获取并覆盖 EntityRenderDispatcher 的 cameraOrientation 字段；
  2. 在 OrthographicViewport（正交模式和透视模式）以及 SpellSnapshotRenderer 渲染实体列表之前，保存原相机朝向，将 dispatcher 的相机朝向替换为视口逆旋转四元数；实体遍历与队列构建完成后在
inally 块中精确恢复。


### 11. 卡面拍照确认弹窗与动态卡面贴图实时更新机制
- **背景与迁移**：
  在 SpellPreviewScreen 视口中点击 拍照卡面后，通过 84x128 离屏帧缓冲渲染带边框与弹幕立绘的卡面图，唤起 SpellCardSnapshotConfirmScreen 大尺寸预览弹窗。
- **机制与实现**：
  1. 确认后调用 SpellCardTextureCache.saveLocalSnapshot，同时以完整命名空间 ID（
amespace:path）、无命名空间短 ID（path）和规范定义哈希（canonicalHash）三路键持久化至本地 spell_snapshots/ 目录；
  2. 运行时向 TextureManager 注册 DynamicTexture；若内存中已存在旧纹理，调用 oldDyn.setPixels(img); oldDyn.upload(); 在 GPU 显存内直接热替换；
  3. SpellCardItemRenderer 在物品渲染时优先通过本地快照缓存提取 DynamicTexture，使手持或展示框中的符卡立绘实时响应拍照变更。

### 12. 符卡施放后手动 Shift+右键 取消打断与 Proxy/弹幕清理机制
- **背景与问题**：
  1.21 迁移后，GrazeHelper.tryForceCloseSpell 仅清理了非符卡草稿状态，丢失了对正在施放符卡代理（SpellContainer.forceCloseActiveSpell）的调用，导致符卡施放后按下 Shift+右键 无法打断。
- **解决方案**：
  在 GrazeHelper.tryForceCloseSpell 中补全判断：
  `java
  if (!SpellContainer.hasActiveSpell(player)) return false;
  var cap = GrazeCapability.HOLDER.get(player);
  if (cap.isNonSpellActive(spellCardKey(stack))) {
      SpellContainer.clearActiveNonSpell(player);
      cap.clearActiveNonSpellCard();
      return true;
  }
  return SpellContainer.forceCloseActiveSpell(player, spellCardKey(stack));
  `

orceCloseActiveSpell 会触发 proxy.cleanup(PLAYER_CANCEL)，进而调用 raseAllDanmaku 清除当前在场所有生成的弹幕，打碎法术血条，并在 Action Bar 提示 已手动取消当前符卡施放。

## 4. Minecraft 1.21+ 自定义 UI 渲染规范与高斯模糊（Gaussian Blur）排查

### 4.1 背景机理与问题
在 Minecraft 1.20.2+ / 1.21+ 中，
et.minecraft.client.gui.screens.Screen.render(GuiGraphics, int, int, float) 默认在第一行自动调用 	his.renderBackground(guiGraphics, mouseX, mouseY, partialTick)。
原版
enderBackground 默认实现会调用 	his.renderBlurredBackground(partialTick)，该方法会触发 GameRenderer.processBlurEffect(...) 对整个游戏世界/主画面执行全屏高斯模糊后处理着色器，并叠加
enderMenuBackground。

若自定义 Screen（如卡面拍照确认弹窗 SpellCardSnapshotConfirmScreen、符卡市场 SpellMarketScreen、详情页 SpellDetailScreen、上传弹窗 SpellUploadDialog、AI 提示词/Diff 弹窗等）在
ender 中调用了 super.render(...) 且未重写
enderBackground，游戏背景将被强行施加高斯模糊（呈现色块模糊、灰暗且影响背景视口清晰度）。
若代码还在
ender() 开头手动调用了
enderBackground(...)，而末尾又调用了 super.render(...)，模糊着色器和半透明背景将被重复执行两次，造成画面发灰、文字与图层被覆盖、多倍性能浪费。

### 4.2 铁律规范（涉及新 UI 必须遵守）
1. **必须显式重写
enderBackground 为 no-op**：
   所有继承自 Screen 的自定义 UI 界面（包括全屏界面与弹窗子界面），**必须显式重写
enderBackground 为空操作（no-op）**：
   `java
   @Override
   public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
       // No-op: 禁用 1.21+ 原版高斯模糊 (renderBlurredBackground)，由当前 UI 在 render() 中统一控制背景
   }
   `
2. **禁止在
ender() 中调用
enderBackground(...)**：
   在
ender() 方法最开头，使用 guiGraphics.fill(...) 显式绘制所需的纯色/半透明黑色背景遮罩：
   - 弹窗/确认框遮罩：guiGraphics.fill(0, 0, this.width, this.height, 0x90000000); 或  x99000000;
   - 全屏深色背景：guiGraphics.fill(0, 0, this.width, this.height, 0xD0101010); 或  xFF14141E;
3. **安全调用 super.render(guiGraphics, mouseX, mouseY, partialTick)**：
   因为
enderBackground 已被覆写为 no-op，super.render 将仅负责安全遍历并渲染子组件（Widgets / Buttons），绝不会误触发全屏模糊着色器，也不会覆盖已经绘制的文本与图形元素。

## 5. 符卡 No-Hit 认证体系与 STG 战斗模式迁移总结

### 5.1 架构与职责划分
1. **认证生命周期状态机 (CertificationController & CertificationState)**：
   - 流程：DRAFT -> QUOTED -> DEPOSIT_PAID -> PREPARE -> ACTIVE -> SUCCESS | FAILED | ABORTED | SYSTEM_ERROR；
   - 具有严格的服务端权威性与全局并发控制（由 CertificationManager 保证每玩家同时最多 1 个认证，且受服务端最大并发数约束）。
2. **专属认证悬浮实体 (SpellCertificationEntity)**：
   - 在独立模组 gensokyo-danmaku 中继承自通用施法实体 ShooterEntity；
   - 隐形 (setInvisible(true)) 且悬浮 (setNoGravity(true))，具备无击退属性，专门承载认证期间的符卡弹幕释放与魔法阵投影；
   - 当玩家弹幕击中该实体时扣除其符卡生命值；当血量归零或时间耗尽（在生存判定模式下）宣告认证通过。
3. **No-Hit 接触网关 (CertificationContactGateway & GrazeCapability)**：
   - 在玩家弹幕碰撞与受击时，若玩家当前有进行中的认证（CertificationManager.INSTANCE.getActiveTrial(sp)）：
     - 触发 Auto-Bomb 时判定 	rial.onPlayerBomb() 并结束认证；
     - 受到弹幕命中扣血时触发 	rial.onProjectileContact(sp)，判定 No-Hit 失败。
4. **NeoForge 1.21 网络通讯体系 (GDMPackets & Record Payload)**：
   - 所有认证相关网络包统一采用 public record Xxx(...) implements SerialPacketBase<Xxx> 格式；
   - 包含报价请求/应答、开始/终止、实时进度投影、奖励发放及截图同步全部 10 个数据包。
5. **UI 与 HUD 接入规范**：
   - [CertificationScreen](file:///D:/IdeaProjects/gensokyo-danmaku/src/main/java/dev/xkmc/gensokyodanmaku/client/screen/CertificationScreen.java) 严格遵循铁律，重写
enderBackground 为 no-op，彻底杜绝 1.21+ 的全屏高斯模糊；
   - [CertificationHud](file:///D:/IdeaProjects/gensokyo-danmaku/src/main/java/dev/xkmc/gensokyodanmaku/client/hud/CertificationHud.java) 监听客户端 RenderGuiEvent.Post 渲染 No-Hit 认证结果与倒计时。
