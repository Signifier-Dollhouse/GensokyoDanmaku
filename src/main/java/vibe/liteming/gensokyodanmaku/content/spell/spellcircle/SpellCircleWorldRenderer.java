package vibe.liteming.gensokyodanmaku.content.spell.spellcircle;
import dev.xkmc.fastprojectileapi.spellcircle.SpellCircleHolder;


import net.minecraft.resources.ResourceLocation;

import com.mojang.blaze3d.vertex.PoseStack;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterRenderer;
import vibe.liteming.gensokyodanmaku.client.render.NothingRenderer;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(value = Dist.CLIENT, modid = GensokyoDanmaku.MODID)
public class SpellCircleWorldRenderer {

	@SubscribeEvent
	public static void render(RenderLevelStageEvent event) {
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
		Vec3 camera = event.getCamera().getPosition();
		float pTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
		PoseStack pose = event.getPoseStack();
		MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();
		boolean rendered = false;
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (isFirstPersonCameraEntity(mc, entity)) {
				continue;
			}
			EntityRenderer<?> renderer = dispatcher.getRenderer(entity);
			if (usesDirectSpellCircleRenderer(renderer)) {
				continue;
			}
			if (!hasRenderableSpellCircle(entity, pTick)) {
				continue;
			}
			if (!shouldRender(renderer, entity, event.getFrustum(), camera)) {
				continue;
			}
			double x = Mth.lerp(pTick, entity.xOld, entity.getX()) - camera.x;
			double y = Mth.lerp(pTick, entity.yOld, entity.getY()) - camera.y;
			double z = Mth.lerp(pTick, entity.zOld, entity.getZ()) - camera.z;
			int light = LevelRenderer.getLightColor(mc.level, entity.blockPosition());
			pose.pushPose();
			pose.translate(x, y, z);
			renderEntityCircle(pose, buffer, light, entity, pTick, dispatcher.cameraOrientation());
			pose.popPose();
			rendered = true;
		}
		if (rendered) {
			buffer.endLastBatch();
		}
	}

	private static boolean isFirstPersonCameraEntity(Minecraft mc, Entity entity) {
		return mc.options.getCameraType().isFirstPerson() && entity == mc.getCameraEntity();
	}

	private static boolean usesDirectSpellCircleRenderer(EntityRenderer<?> renderer) {
		return renderer instanceof ShooterRenderer<?>;
	}

	private static boolean hasRenderableSpellCircle(Entity entity, float pTick) {
		EntitySpellCircleManager.State state = EntitySpellCircleManager.getClientOverride(entity);
		if (state != null) {
			return state.enabled() && state.circle() != null && state.size() > 0;
		}
		if (entity instanceof net.minecraft.world.entity.player.Player player) {
			GrazeCapability cap = GrazeCapability.HOLDER.get(player);
			return cap != null && cap.shouldRenderPlayerStgCircle();
		}
		if (entity instanceof SpellCircleHolder holder) {
			return holder.shouldShowSpellCircle() && holder.getSpellCircle() != null && holder.getCircleSize(pTick) > 0;
		}
		return false;
	}

	@SuppressWarnings({"rawtypes", "unchecked"})
	private static boolean shouldRender(EntityRenderer renderer, Entity entity, Frustum frustum, Vec3 camera) {
		// Invisible certification hosts deliberately use NothingRenderer for the
		// entity model, but their boss circle is still a world-space projection.
		if (renderer instanceof NothingRenderer) {
			return frustum.isVisible(entity.getBoundingBox().inflate(2.0));
		}
		return renderer.shouldRender(entity, frustum, camera.x, camera.y, camera.z);
	}

	private static final ResourceLocation SPELL_TEXTURE = GensokyoDanmaku.loc("textures/entities/spell_circle.png");

	private static <T extends Entity> void renderEntityCircle(
			PoseStack pose, MultiBufferSource buffer, int light, T entity,
			float pTick, org.joml.Quaternionf front) {
		ResourceLocation rl = null;
		float scale = 0;
		EntitySpellCircleManager.State override = EntitySpellCircleManager.getClientOverride(entity);
		if (override != null) {
			if (!override.enabled() || override.circle() == null) return;
			rl = override.circle();
			scale = override.size();
		} else if (entity instanceof net.minecraft.world.entity.player.Player player) {
			var playerState = GrazeCapability.get(player);
			if (playerState == null || !playerState.shouldRenderPlayerStgCircle()) return;
			rl = PlayerStgSpellCircle.PLAYER_STG;
			scale = 1;
		} else if (entity instanceof SpellCircleHolder holder) {
			if (!holder.shouldShowSpellCircle()) return;
			rl = holder.getSpellCircle();
			scale = holder.getCircleSize(pTick);
		}
		if (rl == null || scale <= 0) return;
		SpellComponent component = SpellCircleConfig.getFromConfig(rl);
		if (component == null) return;
		GrazeCapability playerState = entity instanceof net.minecraft.world.entity.player.Player player
				? GrazeCapability.get(player) : null;
		float alpha = 1;
		if (playerState != null && PlayerStgSpellCircle.PLAYER_STG.equals(rl)) {
			alpha = SpellCircleLifeAlpha.compute(playerState);
			if (!SpellCircleLifeAlpha.shouldRender(alpha)) return;
		}
		SpellComponent.RenderHandle handle = new SpellComponent.RenderHandle(pose,
				buffer,
				SpellRenderState.getSpell(SPELL_TEXTURE),
				entity.tickCount + pTick, light);
		handle.alpha = alpha;
		pose.pushPose();
		pose.translate(0, entity.getBbHeight() / 2, 0);
		pose.scale(scale / 16f, scale / 16f, scale / 16f);
		if (front != null) {
			pose.mulPose(front);
			pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F));
		}
		component.render(handle);
		if (component.player_stg_resources && playerState != null) {
			PlayerStgSpellCircle.renderResources(handle, playerState);
		}
		SpellProgressCircleRenderer.render(pose, buffer, light, entity, pTick, handle.alpha);
		pose.popPose();
	}
}
