package vibe.liteming.gensokyodanmaku.mixin;

import dev.xkmc.danmakuapi.content.entity.DanmakuLaserEntity;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import vibe.liteming.gensokyodanmaku.compat.stg.DanmakuApiStgBridge;

/** Keeps API laser hit iteration while routing Youkai hits on players through GD. */
@Mixin(value = DanmakuLaserEntity.class, remap = false)
public abstract class DanmakuApiLaserHitMixin {

	@Redirect(method = "onHit", at = @At(value = "INVOKE",
			target = "Ldev/xkmc/danmakuapi/content/entity/DanmakuLaserEntity;hurtTarget(Lnet/minecraft/world/phys/EntityHitResult;)V",
			remap = false), remap = false)
	private void gd$routeYoukaiHit(DanmakuLaserEntity danmaku, EntityHitResult hit) {
		if (!DanmakuApiStgBridge.handleYoukaiHit(danmaku, hit)) danmaku.hurtTarget(hit);
	}
}
