package vibe.liteming.gensokyodanmaku.client.render.danmaku;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.xkmc.danmakuapi.content.render.*;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.fastprojectileapi.render.ProjectileRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import java.util.List;
import java.util.function.Consumer;

/** YH's independently tinted and white yinyang layers. */
public record LayeredRotatingProjectileType(ResourceLocation tintTex, ResourceLocation whiteTex, DisplayType display, double rot)
		implements RenderableDanmakuType<LayeredRotatingProjectileType, LayeredRotatingProjectileType.Instance> {
	@Override public void start(MultiBufferSource buffer, List<Instance> list) {
		write(buffer, list, tintTex, false);
		write(buffer, list, whiteTex, true);
	}
	private void write(MultiBufferSource buffer, List<Instance> list, ResourceLocation tex, boolean white) {
		var writer = new BulkDataWriter(buffer.getBuffer(DanmakuRenderStates.danmaku(tex, display)), list.size());
		for (var instance : list) {
			int color = white ? instance.color & 0xff000000 | 0xffffff : instance.color;
			writer.addVertex(instance.matrix, .5f, .5f, 0, 1, 0, color);
			writer.addVertex(instance.matrix, .5f, -.5f, 0, 1, 1, color);
			writer.addVertex(instance.matrix, -.5f, -.5f, 0, 0, 1, color);
			writer.addVertex(instance.matrix, -.5f, .5f, 0, 0, 0, color);
		}
		writer.flush();
	}
	@Override public void create(Consumer<Instance> holder, ProjectileRenderer<?> renderer, SimplifiedProjectile e,
			PoseStack pose, float partialTick) {
		pose.mulPose(renderer.cameraOrientation());
		pose.mulPose(Axis.ZP.rotationDegrees((e.tickCount + partialTick) * 360f / (float) rot));
		holder.accept(new Instance(new Matrix4f(pose.last().pose()), DanmakuRenderStates.fading(display, -1, renderer, e)));
	}
	public record Instance(Matrix4f matrix, int color) {}
}
