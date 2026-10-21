package vibe.liteming.gensokyodanmaku.client.render.danmaku;

import dev.xkmc.danmakuapi.content.entity.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.xkmc.danmakuapi.api.GrazeHelper;
import vibe.liteming.gensokyodanmaku.content.client.DanmakuClientState;
import dev.xkmc.danmakuapi.content.item.LaserItem;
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
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public class ItemLaserRenderer<T extends ItemLaserEntity> extends EntityRenderer<T> implements ProjectileRenderer<T> {

	public ItemLaserRenderer(EntityRendererProvider.Context pContext) {
		super(pContext);
	}

	protected int getBlockLightLevel(T e, BlockPos pPos) {
		return e.fullBright() ? 15 : super.getBlockLightLevel(e, pPos);
	}

	@Override
	public boolean shouldRender(T pLivingEntity, Frustum pCamera, double pCamX, double pCamY, double pCamZ) {
		return true;
	}

	@Override
	public double fading(SimplifiedProjectile e) {
		if (entityRenderDispatcher.camera.getEntity() == e.getOwner() ||
				DanmakuClientState.isFriendlyToLocalPlayer(e)) {
			return YHModConfig.CLIENT.selfDanmakuFading.get();
		}
		return vibe.liteming.gensokyodanmaku.content.client.DanmakuClientState.isLocalPlayerSuppressed() ? YHModConfig.CLIENT.selfDanmakuFading.get() : 1;
	}

	@Override
	public Quaternionf cameraOrientation() {
		return entityRenderDispatcher.cameraOrientation();
	}

	@Override
	public Vec3 getRenderOffset(T e, float f) {
		return new Vec3(0, e.getBbHeight() / 2, 0);
	}

	public void render(T e, float yaw, float pTick, PoseStack pose, MultiBufferSource buffer, int light) {
		vibe.liteming.gensokyodanmaku.compat.ysm.YsmProjectileRenderBridge.withBuffer(buffer, () -> render(e, pTick, pose));
	}

	@Override
	public void render(T e, float pTick, PoseStack pose) {
		if (!(e.getItem().getItem() instanceof LaserItem danmaku)) return;
		if (e.tickCount < 2) return;
		// YH keeps the beam and adds the optional model at its origin.
		vibe.liteming.gensokyodanmaku.compat.ysm.YsmProjectileRenderBridge.render(e, pTick, pose,
				vibe.liteming.gensokyodanmaku.compat.ysm.YsmProjectileRenderBridge.buffer(),
				net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, fading(e));
		pose.pushPose();
		float scale = e.percentOpen(pTick);
		Vec3 oldDir = Vec3.directionFromRotation(e.xRotO, e.yRotO);
		Vec3 newDir = Vec3.directionFromRotation(e.getXRot(), e.getYRot());
		Vec3 direction = oldDir.scale(1 - pTick).add(newDir.scale(pTick));
		direction = direction.lengthSqr() < 1.0e-12 ? newDir : direction.normalize();
		float renderYaw = (float) -Math.toDegrees(Math.atan2(direction.x, direction.z));
		float pitch = (float) -Math.toDegrees(Math.atan2(direction.y, direction.horizontalDistance()));
		pose.mulPose(Axis.YP.rotationDegrees(-renderYaw));
		pose.mulPose(Axis.XP.rotationDegrees(pitch + 90));
		pose.scale(e.getBbWidth() * scale, e.effectiveLength(pTick), e.getBbWidth() * scale);
		danmaku.getTypeForRender().create(this, e, pose, pTick);
		pose.popPose();
	}

	public ResourceLocation getTextureLocation(T pEntity) {
		return TextureAtlas.LOCATION_BLOCKS;
	}

}
