package vibe.liteming.gensokyodanmaku.client.render.danmaku;

import dev.xkmc.danmakuapi.content.entity.*;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xkmc.danmakuapi.api.GrazeHelper;
import vibe.liteming.gensokyodanmaku.content.client.DanmakuClientState;
import dev.xkmc.danmakuapi.content.item.DanmakuItem;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.fastprojectileapi.render.ProjectileRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public class ItemBulletRenderer<T extends ItemBulletEntity> extends EntityRenderer<T> implements ProjectileRenderer<T> {
	private float renderPartialTick;
	public void preparePartialTick(float partialTick) { renderPartialTick = partialTick; }

	public int renderTint(SimplifiedProjectile entity, int fallback) {
		if (entity instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity bullet
				&& bullet.hasCustomTint()) return bullet.getRenderTint(renderPartialTick);
		if (entity instanceof ItemBulletEntity bullet && bullet.getItem().getItem() instanceof DanmakuItem item
				&& item.type instanceof vibe.liteming.gensokyodanmaku.init.registrate.GDMBullets.Shape)
			return 0xff000000 | item.color.getFireworkColor();
		return fallback;
	}

	public ItemBulletRenderer(EntityRendererProvider.Context pContext) {
		super(pContext);
	}

	protected int getBlockLightLevel(T e, BlockPos pPos) {
		return e.fullBright() ? 15 : super.getBlockLightLevel(e, pPos);
	}

	@Override
	public double fading(SimplifiedProjectile e) {
		double selfFading = YHModConfig.CLIENT.selfDanmakuFading.get();
		if (entityRenderDispatcher.camera.getEntity() == e.getOwner() ||
				DanmakuClientState.isFriendlyToLocalPlayer(e)) {
			double dist = entityRenderDispatcher.camera.getPosition().distanceTo(e.position());
			if (e instanceof ItemBulletEntity ibe && ibe.getItem().getItem() instanceof DanmakuItem item)
				selfFading = item.modifyFading(selfFading);
			return Math.clamp((dist - 2) / 12, 0, 1) * selfFading;
		}
		double fading = YHModConfig.CLIENT.farDanmakuFading.get();
		double global = vibe.liteming.gensokyodanmaku.content.client.DanmakuClientState.isLocalPlayerSuppressed() ? selfFading : 1;
		if (fading == 0) return global;
		double dist = entityRenderDispatcher.camera.getPosition().distanceTo(e.position());
		double start = YHModConfig.CLIENT.fadingStart.get();
		double end = YHModConfig.CLIENT.fadingEnd.get();
		if (dist < start) return global;
		return DanmakuVisualMath.distanceFade(dist, start, end, fading) * global;
	}

	public boolean shouldRender(T e, Frustum frustum, double camx, double camy, double camz) {
		Entity cam = this.entityRenderDispatcher.camera.getEntity();
		boolean self = e.getOwner() == cam || DanmakuClientState.isFriendlyToLocalPlayer(e);
		if (!self || e.tickCount >= 40) return true;
		double dh = e.getBbHeight() / 2;
		double dist = cam.getEyePosition().distanceToSqr(e.position().add(0, dh, 0));
		double dy = Math.abs(cam.getEyeY() - e.getY() - dh);
		return dist > 12 || dy > 0.1 + dh * 2 && dist > 4;
	}

	@Override
	public Quaternionf cameraOrientation() {
		return entityRenderDispatcher.cameraOrientation();
	}

	public void render(T e, float yaw, float pTick, PoseStack pose, MultiBufferSource buffer, int light) {
		vibe.liteming.gensokyodanmaku.compat.ysm.YsmProjectileRenderBridge.withBuffer(buffer, () -> render(e, pTick, pose));
	}

	@Override
	public Vec3 getRenderOffset(T e, float f) {
		return new Vec3(0, e.getBbHeight() / 2, 0);
	}

	@Override
	public void render(T e, float pTick, PoseStack pose) {
		if (!(e.getItem().getItem() instanceof DanmakuItem danmaku)) return;
		if (vibe.liteming.gensokyodanmaku.compat.ysm.YsmProjectileRenderBridge.render(e, pTick, pose,
				vibe.liteming.gensokyodanmaku.compat.ysm.YsmProjectileRenderBridge.buffer(),
				net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, fading(e))) return;
		renderPartialTick = pTick;
		// API textures are pre-coloured by DyeColor. Custom ARGB/animations need
		// neutral art, otherwise the old dye multiplies and distorts the tint.
		if (e instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity bullet
				&& bullet.hasCustomTint()) danmaku = danmaku.type.get(net.minecraft.world.item.DyeColor.WHITE).get();
		pose.pushPose();
		float scale = e.scale();
		pose.scale(scale, scale, scale);
		danmaku.getTypeForRender().create(this, e, pose, pTick);
		pose.popPose();
	}

	public ResourceLocation getTextureLocation(T pEntity) {
		return TextureAtlas.LOCATION_BLOCKS;
	}

}
