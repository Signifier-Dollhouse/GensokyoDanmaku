package vibe.liteming.gensokyodanmaku.compat.ysm;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Quaternionf;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.ProjectileModel;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

/** YH model transforms/budgets over OYSM's optional explicit-entry API. */
@EventBusSubscriber(modid = GensokyoDanmaku.MODID, value = Dist.CLIENT)
public final class YsmProjectileRenderBridge {
	private static final Map<Entity, Long> RENDERED = new IdentityHashMap<>();
	private static final Map<String, Integer> COUNTS = new HashMap<>();
	private static long frame;
	private static Level level;
	private static boolean probed;
	private static Method renderVisible, resolve, kind, forget;
	private static MultiBufferSource bufferOverride;
	private YsmProjectileRenderBridge() {}

	private static boolean probe() {
		if (!probed) {
			probed = true;
			try {
				Class<?> api = Class.forName("rip.ysm.api.client.ExternalModelRenderAPI");
				var draw = api.getMethod("renderVisible", Entity.class, String.class, String.class, String.class,
						float.class, float.class, float.class, PoseStack.class, MultiBufferSource.class, int.class);
				resolve = api.getMethod("resolve", String.class);
				forget = api.getMethod("forget", Entity.class);
				kind = Class.forName("rip.ysm.api.ModelReference").getMethod("kind");
				renderVisible = draw;
			} catch (ReflectiveOperationException | LinkageError ignored) { renderVisible = null; }
		}
		return renderVisible != null;
	}

	@SubscribeEvent public static void beginFrame(RenderFrameEvent.Pre event) {
		var current = Minecraft.getInstance().level;
		if (level != current) { clear(); level = current; }
		frame++;
		COUNTS.clear();
	}
	@SubscribeEvent public static void endFrame(RenderFrameEvent.Post event) {
		RENDERED.entrySet().removeIf(entry -> {
			if (entry.getValue() >= frame - 2) return false;
			forget(entry.getKey());
			return true;
		});
	}
	public static void clear() {
		RENDERED.keySet().forEach(YsmProjectileRenderBridge::forget);
		RENDERED.clear(); COUNTS.clear(); bufferOverride = null;
	}
	private static void forget(Entity source) {
		if (!probe()) return;
		try { forget.invoke(null, source); } catch (ReflectiveOperationException | LinkageError ignored) { }
	}
	/** Preview/snapshot callers supply their own buffer to the API's bufferless render interface. */
	public static void withBuffer(MultiBufferSource buffer, Runnable render) {
		var previous = bufferOverride;
		bufferOverride = buffer;
		try { render.run(); } finally { bufferOverride = previous; }
	}
	public static MultiBufferSource buffer() {
		return bufferOverride != null ? bufferOverride : Minecraft.getInstance().renderBuffers().bufferSource();
	}

	public static boolean delegateProjectileRender(SimplifiedProjectile projectile, float yaw, float tick, PoseStack pose, MultiBufferSource buffer, int light) {
		return render(projectile, tick, pose, buffer, light, 1);
	}
	public static boolean render(SimplifiedProjectile projectile, float partialTick, PoseStack pose,
			MultiBufferSource buffer, int light, double fading) {
		ProjectileModel config;
		float baseScale;
		int tint = 0xffffffff;
		if (projectile instanceof RuntimeDanmakuBulletEntity bullet) {
			config = bullet.ysmProjectile(); baseScale = bullet.scale();
			if (bullet.hasCustomTint()) tint = bullet.getRenderTint(partialTick);
			else if (bullet.getItem().getItem() instanceof dev.xkmc.danmakuapi.content.item.DanmakuItem item)
				tint = 0xff000000 | item.color.getFireworkColor();
		} else if (projectile instanceof RuntimeDanmakuLaserEntity laser) {
			config = laser.ysmProjectile(); baseScale = laser.scale();
		} else return false;
		if (!config.enabled() || !probe()) return false;
		String key = (projectile instanceof RuntimeDanmakuBulletEntity ? "bullet|" : "laser|")
				+ config.model + "|" + config.maxInstances;
		int ordinal = COUNTS.getOrDefault(key, 0);
		COUNTS.put(key, ordinal + 1);
		if (ordinal >= config.maxInstances) return false;
		try {
			var reference = ((Optional<?>) resolve.invoke(null, config.model)).orElse(null);
			if (reference == null) return false;
			boolean nativeProjectile = "PROJECTILE".equals(kind.invoke(reference).toString());
			float yaw = Mth.rotLerp(partialTick, projectile.yRotO, projectile.getYRot());
			float pitch = Mth.rotLerp(partialTick, projectile.xRotO, projectile.getXRot());
			Vec3 forward = Vec3.directionFromRotation(pitch, yaw).normalize();
			Vec3 referenceUp = Math.abs(forward.y) > .999 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
			Vec3 right = referenceUp.cross(forward).normalize();
			Vec3 up = forward.cross(right).normalize();
			float scale = baseScale * config.scale;
			Vec3 offset = forward.scale(config.forward * scale).add(right.scale(config.right * scale)).add(up.scale(config.up * scale));
			int argb = (int) ((tint >>> 24) * Math.clamp(fading, 0, 1)) << 24 | tint & 0xffffff;
			pose.pushPose();
			try {
				pose.translate(offset.x, offset.y, offset.z);
				pose.scale(scale, scale, scale);
				if (config.tilt != 0) pose.mulPose(new Quaternionf().rotationAxis((float) Math.toRadians(config.tilt),
						(float) forward.x, (float) forward.y, (float) forward.z));
				RENDERED.put(projectile, frame);
				boolean consumed = Boolean.TRUE.equals(renderVisible.invoke(null, projectile, config.model, null, null,
						(nativeProjectile ? -yaw : yaw) + config.yaw,
						(nativeProjectile ? -pitch : pitch) + config.pitch, partialTick, pose,
						argb == 0xffffffff ? buffer : new TintingBuffer(buffer, argb), light));
				return consumed;
			} finally { pose.popPose(); }
		} catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { return false; }
	}

	private record TintingBuffer(MultiBufferSource delegate, int tint) implements MultiBufferSource {
		@Override public VertexConsumer getBuffer(RenderType type) { return new TintedVertex(delegate.getBuffer(type), tint); }
	}
	private record TintedVertex(VertexConsumer delegate, int tint) implements VertexConsumer {
		@Override public VertexConsumer addVertex(float x, float y, float z) { delegate.addVertex(x, y, z); return this; }
		@Override public VertexConsumer setColor(int r, int g, int b, int a) {
			delegate.setColor(r * (tint >> 16 & 255) / 255, g * (tint >> 8 & 255) / 255,
					b * (tint & 255) / 255, a * (tint >>> 24) / 255); return this;
		}
		@Override public VertexConsumer setUv(float u, float v) { delegate.setUv(u, v); return this; }
		@Override public VertexConsumer setUv1(int u, int v) { delegate.setUv1(u, v); return this; }
		@Override public VertexConsumer setUv2(int u, int v) { delegate.setUv2(u, v); return this; }
		@Override public VertexConsumer setNormal(float x, float y, float z) { delegate.setNormal(x, y, z); return this; }
	}
}
