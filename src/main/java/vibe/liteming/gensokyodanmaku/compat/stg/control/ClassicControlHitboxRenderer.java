package vibe.liteming.gensokyodanmaku.compat.stg.control;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xkmc.danmakuapi.content.virtual.ClientDanmakuCache;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Reuses the existing danmaku hitbox lines while the classic focus key is held. */
@EventBusSubscriber(value = Dist.CLIENT, modid = GensokyoDanmaku.MODID)
public final class ClassicControlHitboxRenderer {

	private ClassicControlHitboxRenderer() {
	}

	@SubscribeEvent
	public static void render(RenderLevelStageEvent event) {
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES
				|| !ClassicControlClient.shouldRenderFocusHitbox()) return;
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) return;
		Vec3 camera = event.getCamera().getPosition();
		PoseStack pose = event.getPoseStack();
		var bufferSource = minecraft.renderBuffers().bufferSource();
		var vertexConsumer = bufferSource.getBuffer(RenderType.lines());
		ClientDanmakuCache.renderPlayerHitbox(pose, vertexConsumer,
				minecraft.player, camera.x, camera.y, camera.z, event.getPartialTick().getGameTimeDeltaPartialTick(true));
		bufferSource.endBatch(RenderType.lines());
	}
}
