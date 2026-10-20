package vibe.liteming.gensokyodanmaku.mixin;

import dev.xkmc.danmakuapi.content.entity.DanmakuBulletEntity;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import vibe.liteming.gensokyodanmaku.compat.stg.DanmakuApiStgBridge;

/** Keeps the API bullet's normal expiry while routing Youkai hits on players through GD. */
@Mixin(value = DanmakuBulletEntity.class, remap = false)
public abstract class DanmakuApiBulletHitMixin {

	@Redirect(method = "onHitEntity", at = @At(value = "INVOKE",
			target = "Ldev/xkmc/danmakuapi/content/entity/DanmakuBulletEntity;hurtTarget(Lnet/minecraft/world/phys/EntityHitResult;)V",
			remap = false), remap = false)
	private void gd$routeYoukaiHit(DanmakuBulletEntity danmaku, EntityHitResult hit) {
		if (!DanmakuApiStgBridge.handleYoukaiHit(danmaku, hit)) danmaku.hurtTarget(hit);
	}
}
