package vibe.liteming.gensokyodanmaku.mixin.client;

import dev.xkmc.danmakuapi.content.virtual.ClientDanmakuCache;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rendering optimizations are independent of authoritative projectile lifecycle. */
@Mixin(value = ClientDanmakuCache.class, remap = false)
public abstract class ClientDanmakuRenderMixin {
	@Inject(method = "maybeRenderEntity", at = @At("HEAD"))
	private void gensokyoDanmaku$insideGiant(net.minecraft.client.renderer.entity.EntityRenderDispatcher dispatcher,
			net.minecraft.client.renderer.culling.Frustum frustum, SimplifiedProjectile entity,
			double x, double y, double z, float partialTick, com.mojang.blaze3d.vertex.PoseStack pose,
			com.mojang.blaze3d.vertex.VertexConsumer hitboxes, CallbackInfo ci) {
		if (entity instanceof dev.xkmc.danmakuapi.content.entity.ItemBulletEntity bullet)
			vibe.liteming.gensokyodanmaku.client.render.danmaku.GiantDanmakuScreenOverlay.accept(bullet, partialTick, x, y, z);
	}

	@Inject(method = "renderEntity", at = @At("HEAD"), cancellable = true)
	private void gensokyoDanmaku$billboard(SimplifiedProjectile entity,
			net.minecraft.client.renderer.entity.EntityRenderer<?> renderer,
			double x, double y, double z, float partialTick, com.mojang.blaze3d.vertex.PoseStack pose,
			com.mojang.blaze3d.vertex.VertexConsumer hitboxes, CallbackInfo ci) {
		// Preserve the API's diagnostic hitbox pass, including its render offset handling.
		if (hitboxes != null || !(entity instanceof dev.xkmc.danmakuapi.content.entity.ItemBulletEntity bullet)
				|| !(renderer instanceof vibe.liteming.gensokyodanmaku.client.render.danmaku.ItemBulletRenderer<?> bulletRenderer)) return;
		if (vibe.liteming.gensokyodanmaku.client.render.danmaku.BillboardProjectileBatch.render(
				bullet, bulletRenderer, x, y, z, partialTick, pose)) ci.cancel();
	}

}
