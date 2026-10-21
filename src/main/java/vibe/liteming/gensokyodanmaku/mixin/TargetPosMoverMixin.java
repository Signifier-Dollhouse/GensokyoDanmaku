package vibe.liteming.gensokyodanmaku.mixin;

import dev.xkmc.danmakuapi.content.spell.mover.MoverInfo;
import dev.xkmc.danmakuapi.content.spell.mover.TargetPosMover;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import vibe.liteming.gensokyodanmaku.content.spell.mover.MoverOwner;

/** YH movers accept living shooters; the API's self() only accepts projectiles. */
@Mixin(value = TargetPosMover.class, remap = false)
public abstract class TargetPosMoverMixin {

	@Redirect(method = "move", at = @At(value = "INVOKE",
			target = "Ldev/xkmc/fastprojectileapi/entity/SimplifiedProjectile;rot()Lnet/minecraft/world/phys/Vec3;",
			remap = false), remap = false)
	private Vec3 gd$stationaryRotation(SimplifiedProjectile projectile, MoverInfo info) {
		return projectile == null ? MoverOwner.rotation(info) : projectile.rot();
	}
}
