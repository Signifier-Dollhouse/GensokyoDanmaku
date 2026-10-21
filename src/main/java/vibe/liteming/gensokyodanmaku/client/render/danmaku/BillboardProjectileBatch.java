package vibe.liteming.gensokyodanmaku.client.render.danmaku;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xkmc.danmakuapi.content.entity.ItemBulletEntity;
import dev.xkmc.danmakuapi.content.item.DanmakuItem;
import dev.xkmc.danmakuapi.content.render.*;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.fastprojectileapi.render.ProjTypeHolder;
import dev.xkmc.fastprojectileapi.render.ProjectileRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import org.joml.Quaternionf;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity;
import vibe.liteming.gensokyodanmaku.mixin.client.ProjectileTypeAccessor;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Original YH compact billboard path, retaining the actual view basis for editor and shader views. */
public record BillboardProjectileBatch(ResourceLocation tex, DisplayType display, double rotation, ResourceLocation whiteTexture)
		implements RenderableDanmakuType<BillboardProjectileBatch, BillboardProjectileBatch.Instance> {
	public BillboardProjectileBatch(ResourceLocation tex, DisplayType display, double rotation) { this(tex, display, rotation, null); }
	private static final Map<ProjTypeHolder<?, ?>, ProjTypeHolder<BillboardProjectileBatch, Instance>> TYPES = new IdentityHashMap<>();

	/** Called before the API sizes its fixed render queue; never register holders during rendering. */
	public static void prewarm(DanmakuItem item) {
		var holder = item.getTypeForRender();
		var type = ((ProjectileTypeAccessor) holder).gensokyoDanmaku$type();
		if (type instanceof SimpleProjectileType simple) {
			TYPES.put(holder, ProjTypeHolder.wrap(new BillboardProjectileBatch(simple.tex(), simple.display(), 0)));
		} else if (type instanceof RotatingProjectileType rotating) {
			TYPES.put(holder, ProjTypeHolder.wrap(new BillboardProjectileBatch(rotating.tex(), rotating.display(), rotating.rot())));
		} else if (type instanceof LayeredRotatingProjectileType layered) {
			TYPES.put(holder, ProjTypeHolder.wrap(new BillboardProjectileBatch(layered.tintTex(), layered.display(), layered.rot(), layered.whiteTex())));
		}
	}

	public static boolean render(ItemBulletEntity e, ItemBulletRenderer<?> renderer, double x, double y, double z,
			float partialTick, PoseStack pose) {
		if (!(e.getItem().getItem() instanceof DanmakuItem item)) return false;
		// Optional model rendering has its own budgets and must take the normal renderer path.
		if (e instanceof RuntimeDanmakuBulletEntity bullet) {
			if (bullet.ysmProjectile().enabled()) return false;
			if (bullet.hasCustomTint()) item = item.type.get(DyeColor.WHITE).get();
		}
		var batch = TYPES.get(item.getTypeForRender());
		if (batch == null) return false;
		BillboardProjectileBatch type = (BillboardProjectileBatch) ((ProjectileTypeAccessor) batch).gensokyoDanmaku$type();
		renderer.preparePartialTick(partialTick);
		int tint = renderer.renderTint(e, -1);
		// Apply fading once; the mixin also preserves the explicit custom colour.
		int color = DanmakuRenderStates.fading(type.display, tint, renderer, e);
		batch.accept(type.instance(e, renderer.cameraOrientation(), pose, x, y + e.getBbHeight() / 2, z, partialTick, color, e.scale()));
		return true;
	}

	private Instance instance(SimplifiedProjectile e, Quaternionf q, PoseStack pose, double x, double y, double z,
			float partialTick, int color, float scale) {
		var m = pose.last().pose();
		float tx = (float) (m.m00() * x + m.m10() * y + m.m20() * z + m.m30());
		float ty = (float) (m.m01() * x + m.m11() * y + m.m21() * z + m.m31());
		float tz = (float) (m.m02() * x + m.m12() * y + m.m22() * z + m.m32());
		float ax = 1 - 2 * (q.y * q.y + q.z * q.z), ay = 2 * (q.x * q.y + q.z * q.w), az = 2 * (q.x * q.z - q.y * q.w);
		float bx = 2 * (q.x * q.y - q.z * q.w), by = 1 - 2 * (q.x * q.x + q.z * q.z), bz = 2 * (q.y * q.z + q.x * q.w);
		float rx = (m.m00() * ax + m.m10() * ay + m.m20() * az) * scale;
		float ry = (m.m01() * ax + m.m11() * ay + m.m21() * az) * scale;
		float rz = (m.m02() * ax + m.m12() * ay + m.m22() * az) * scale;
		float ux = (m.m00() * bx + m.m10() * by + m.m20() * bz) * scale;
		float uy = (m.m01() * bx + m.m11() * by + m.m21() * bz) * scale;
		float uz = (m.m02() * bx + m.m12() * by + m.m22() * bz) * scale;
		if (rotation != 0) {
			// Match Axis.ZP.rotationDegrees used by the ordinary API path.
            float angle = (e.tickCount + partialTick) * 360f / (float) rotation * ((float) Math.PI / 180f);
            float half = angle * .5f;
            float qz = org.joml.Math.sin(half), qw = org.joml.Math.cosFromSin(qz, half);
            float c = 1 - 2 * qz * qz, s = 2 * qz * qw;
			return new Instance(tx, ty, tz, rx * c + ux * s, ry * c + uy * s, rz * c + uz * s,
					ux * c - rx * s, uy * c - ry * s, uz * c - rz * s, color);
		}
		return new Instance(tx, ty, tz, rx, ry, rz, ux, uy, uz, color);
	}

	@Override public void start(MultiBufferSource buffer, List<Instance> list) {
		var writer = new BulkDataWriter(buffer.getBuffer(DanmakuRenderStates.danmaku(tex, display)), list.size());
		for (var instance : list) instance.write(writer, instance.color);
		writer.flush();
		if (whiteTexture != null) {
			writer = new BulkDataWriter(buffer.getBuffer(DanmakuRenderStates.danmaku(whiteTexture, display)), list.size());
			for (var instance : list) instance.write(writer, instance.color & 0xff000000 | 0xffffff);
			writer.flush();
		}
	}

	@Override public void create(Consumer<Instance> holder, ProjectileRenderer<?> renderer, SimplifiedProjectile e,
			PoseStack pose, float partialTick) {
		holder.accept(instance(e, renderer.cameraOrientation(), pose, 0, 0, 0, partialTick,
				DanmakuRenderStates.fading(display, -1, renderer, e), 1));
	}

	public record Instance(float x, float y, float z, float rx, float ry, float rz, float ux, float uy, float uz, int color) {
		void write(BulkDataWriter writer, int tint) {
			vertex(writer, .5f, .5f, 1, 0, tint);
			vertex(writer, .5f, -.5f, 1, 1, tint);
			vertex(writer, -.5f, -.5f, 0, 1, tint);
			vertex(writer, -.5f, .5f, 0, 0, tint);
		}
		private void vertex(BulkDataWriter writer, float a, float b, float u, float v, int tint) {
			writer.addVertex(x + rx * a + ux * b, y + ry * a + uy * b, z + rz * a + uz * b, u, v, tint);
		}
	}
}
