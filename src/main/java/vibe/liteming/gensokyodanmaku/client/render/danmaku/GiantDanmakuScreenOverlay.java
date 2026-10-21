package vibe.liteming.gensokyodanmaku.client.render.danmaku;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.xkmc.danmakuapi.content.entity.ItemBulletEntity;
import dev.xkmc.danmakuapi.content.item.DanmakuItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.registrate.GDMBullets;

/** YH's inside-sphere material projection, with its original selection hysteresis. */
@EventBusSubscriber(modid = GensokyoDanmaku.MODID, value = Dist.CLIENT)
public final class GiantDanmakuScreenOverlay {
	private static ResourceLocation bestTexture, currentTexture;
	private static int bestColor, currentColor, currentSeenColor;
	private static float bestScore = -1, currentScore, currentSeenScore, alpha;
	private static boolean currentSeen;
	private static net.minecraft.world.level.Level level;

	@SubscribeEvent public static void beginFrame(RenderFrameEvent.Pre event) {
		if (level != Minecraft.getInstance().level) {
			level = Minecraft.getInstance().level;
			currentTexture = null;
			alpha = 0;
		}
		bestTexture = null;
		bestScore = -1;
		currentSeen = false;
		currentSeenScore = -1;
	}

	public static void accept(ItemBulletEntity entity, float partialTick, double camx, double camy, double camz) {
		if (!(entity.getItem().getItem() instanceof DanmakuItem item)
				|| !(item.type instanceof GDMBullets.Shape shape) || !shape.isGiant()) return;
		double x = Mth.lerp(partialTick, entity.xOld, entity.getX());
		double y = Mth.lerp(partialTick, entity.yOld, entity.getY()) + entity.getBbHeight() / 2;
		double z = Mth.lerp(partialTick, entity.zOld, entity.getZ());
		double radius = Math.max(.0001, entity.scale() * .5);
		double dx = camx - x, dy = camy - y, dz = camz - z;
		float score = (float) ((radius - Math.sqrt(dx * dx + dy * dy + dz * dz)) / radius);
		if (score <= 0) return;
		var texture = GensokyoDanmaku.loc("textures/entities/bullet/moon/moon.png");
		int color = entity instanceof RuntimeDanmakuBulletEntity bullet && bullet.hasCustomTint()
				? bullet.getRenderTint(partialTick) : 0xff000000 | item.color.getFireworkColor();
		if (texture.equals(currentTexture) && score > currentSeenScore) {
			currentSeen = true;
			currentSeenColor = color;
			currentSeenScore = score;
		}
		score += texture.equals(currentTexture) ? .25f : 0;
		if (score > bestScore) { bestTexture = texture; bestColor = color; bestScore = score; }
	}

	@SubscribeEvent public static void render(RenderGuiLayerEvent.Post event) {
		if (!event.getName().equals(VanillaGuiLayers.CROSSHAIR) || level == null) return;
		if (currentSeen) { currentColor = currentSeenColor; currentScore = currentSeenScore; }
		else if (bestTexture != null) { currentTexture = bestTexture; currentColor = bestColor; currentScore = Math.max(0, bestScore); }
		float target = bestTexture == null ? 0 : Mth.clamp(.16f + currentScore * .24f, .16f, .42f);
		alpha = Mth.lerp(target > alpha ? .45f : .20f, alpha, target);
		if (alpha <= .01f || currentTexture == null) {
			if (bestTexture == null) currentTexture = null;
			return;
		}
		var graphics = event.getGuiGraphics();
		graphics.flush();
		RenderSystem.disableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.enableBlend();
		RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
				GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
		try {
			RenderSystem.setShaderColor((currentColor >> 16 & 255) / 255f, (currentColor >> 8 & 255) / 255f,
					(currentColor & 255) / 255f, alpha * (currentColor >>> 24) / 255f);
			RenderSystem.setShader(GameRenderer::getPositionTexShader);
			RenderSystem.setShaderTexture(0, currentTexture);
			int width = graphics.guiWidth(), height = graphics.guiHeight();
			float u = 1.35f * Math.max(1, width / (float) Math.max(1, height));
			var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
			var matrix = graphics.pose().last().pose();
			buffer.addVertex(matrix, 0, height, -90).setUv(0, 1.35f);
			buffer.addVertex(matrix, width, height, -90).setUv(u, 1.35f);
			buffer.addVertex(matrix, width, 0, -90).setUv(u, 0);
			buffer.addVertex(matrix, 0, 0, -90).setUv(0, 0);
			BufferUploader.drawWithShader(buffer.buildOrThrow());
		} finally {
			RenderSystem.setShaderColor(1, 1, 1, 1);
			RenderSystem.defaultBlendFunc();
			RenderSystem.disableBlend();
			RenderSystem.depthMask(true);
			RenderSystem.enableDepthTest();
		}
	}
}
