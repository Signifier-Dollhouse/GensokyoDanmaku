package vibe.liteming.gensokyodanmaku.client.render.danmaku;

import dev.xkmc.danmakuapi.content.render.RenderableDanmakuType;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;

import dev.xkmc.danmakuapi.content.render.DisplayType;

import dev.xkmc.fastprojectileapi.render.ProjectileRenderer;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.List;
import java.util.function.Consumer;

public record GiantYinYangSphereProjectileType(DisplayType display, float rotationTicks)
		implements RenderableDanmakuType<GiantYinYangSphereProjectileType, GiantYinYangSphereProjectileType.Ins> {

	public void startDepth(MultiBufferSource buffer, List<Ins> list) {
		VertexConsumer vc = buffer.getBuffer(GDRenderStates.danmakuColorSphereDepth());
		for (var e : list) {
			e.render(vc);
		}
	}

	@Override
	public void start(MultiBufferSource buffer, List<Ins> list) {
		startDepth(buffer, list);
		if (buffer instanceof MultiBufferSource.BufferSource source) source.endBatch(GDRenderStates.danmakuColorSphereDepth());
		VertexConsumer vc = buffer.getBuffer(GDRenderStates.danmakuColorSphere(display()));
		for (var e : list) {
			e.render(vc);
		}
	}

	@Override
	public void create(Consumer<Ins> holder, ProjectileRenderer<?> r, SimplifiedProjectile e, PoseStack pose, float pTick) {
		float rot = rotationTicks <= 0 ? 0 : (e.tickCount + pTick) * 360f / rotationTicks;
		pose.mulPose(Axis.YP.rotationDegrees(rot * 0.35f));
		pose.mulPose(Axis.ZP.rotationDegrees(rot));
		int col = GDRenderStates.fading(display, (e instanceof dev.xkmc.danmakuapi.content.entity.ItemBulletEntity bullet && bullet.getItem().getItem() instanceof dev.xkmc.danmakuapi.content.item.DanmakuItem item ? 0xff000000 | item.color.getFireworkColor() : 0xffffffff), r, e);
		if ((col >>> 24) == 0) return; // Invisible spheres must not enter the depth prepass.
		var m4 = new Matrix4f(pose.last().pose());
		float scale = (float) Math.cbrt(Math.abs(m4.determinant3x3()));
		int seg = segments(scale);
		int ring = rings(scale);
		holder.accept(new Ins(m4, col, seg, ring));
	}

	private int segments(float scale) {
		return DanmakuVisualMath.meshDetail(YHModConfig.CLIENT.giantSphereBaseSegments.get(), scale,
				YHModConfig.CLIENT.adaptiveProjectileMesh.get(), 8, 32);
	}

	private int rings(float scale) {
		return DanmakuVisualMath.meshDetail(YHModConfig.CLIENT.giantSphereBaseRings.get(), scale,
				YHModConfig.CLIENT.adaptiveProjectileMesh.get(), 4, 16);
	}


	public record Ins(Matrix4f m4, int color, int segments, int rings) {


		public void render(VertexConsumer vc) {
			for (int y = 0; y < rings; y++) {
				float v0 = (float) y / rings;
				float v1 = (float) (y + 1) / rings;
				float theta0 = (float) (Math.PI * v0);
				float theta1 = (float) (Math.PI * v1);
				for (int x = 0; x < segments; x++) {
					float u0 = (float) x / segments;
					float u1 = (float) (x + 1) / segments;
					float phi0 = (float) (Math.PI * 2 * u0);
					float phi1 = (float) (Math.PI * 2 * u1);
					int col = faceColor((theta0 + theta1) * 0.5f, (phi0 + phi1) * 0.5f);
					vertex(vc, theta0, phi0, col);
					vertex(vc, theta0, phi1, col);
					vertex(vc, theta1, phi1, col);
					vertex(vc, theta1, phi0, col);
				}
			}
		}

		private int faceColor(float theta, float phi) {
			float sin = (float) Math.sin(theta);
			float x = sin * (float) Math.cos(phi);
			float y = (float) Math.cos(theta);
			float z = sin * (float) Math.sin(phi);
			return materialColor(isBlack(x, y), x, y, z);
		}

		private static boolean isBlack(float x, float y) {
			boolean black = x < 0;
			float top = x * x + (y - 0.5f) * (y - 0.5f);
			float bottom = x * x + (y + 0.5f) * (y + 0.5f);
			if (top <= 0.25f) black = false;
			if (bottom <= 0.25f) black = true;
			if (top <= 0.015f) black = true;
			if (bottom <= 0.015f) black = false;
			return black;
		}

		private int materialColor(boolean black, float x, float y, float z) {
			int alpha = Math.round(FastColor.ARGB32.alpha(color) * 0.92f);
			float light = Mth.clamp(0.86f + y * 0.12f + z * 0.07f - x * 0.04f, 0.68f, 1.04f);
			float rim = Mth.clamp((float) Math.sqrt(x * x + y * y), 0, 1);
			light *= 1 - rim * 0.10f;
			if (black) {
				int r = Math.round((FastColor.ARGB32.red(color) * 0.72f + 14) * light);
				int g = Math.round((FastColor.ARGB32.green(color) * 0.72f + 14) * light);
				int b = Math.round((FastColor.ARGB32.blue(color) * 0.72f + 18) * light);
				return alpha << 24 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
			}
			int r = Math.round(250 * light);
			int g = Math.round(250 * light);
			int b = Math.round(252 * light);
			return alpha << 24 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
		}

		private static int clamp(int val) {
			return Mth.clamp(val, 0, 255);
		}

		private void vertex(VertexConsumer vc, float theta, float phi, int col) {
			float sin = (float) Math.sin(theta);
			float x = sin * (float) Math.cos(phi) * 0.5f;
			float y = (float) Math.cos(theta) * 0.5f;
			float z = sin * (float) Math.sin(phi) * 0.5f;
			vc.addVertex(m4, x, y, z).setColor(col);
		}

	}
}
