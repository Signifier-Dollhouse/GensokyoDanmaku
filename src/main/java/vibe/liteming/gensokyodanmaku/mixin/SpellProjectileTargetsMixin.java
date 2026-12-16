package vibe.liteming.gensokyodanmaku.mixin;

import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.danmakuapi.content.entity.DanmakuBulletEntity;
import dev.xkmc.danmakuapi.content.entity.DanmakuLaserEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.SpellProjectileTargets;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationContactGateway;

/** Keep API physics, but do not overwrite a GD spell's emission-time target policy. */
@Mixin(value = {DanmakuBulletEntity.class, DanmakuLaserEntity.class}, remap = false)
public abstract class SpellProjectileTargetsMixin {

	@Redirect(method = "canHitEntity", at = @At(value = "INVOKE",
			target = "Ldev/xkmc/danmakuapi/api/IDanmakuEntity;canHurt(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)Z",
			remap = false), remap = false)
	private boolean gd$useSpellTargets(Entity owner, Entity target) {
		// Trial entry invalidates an older target snapshot before a hit or graze can consume the shot.
		if (CertificationContactGateway.blocksContact(owner, target)) return false;
		if ((Object) this instanceof SpellProjectileTargets spell) return spell.canHurtSpellTarget(owner, target);
		return IDanmakuEntity.canHurt(owner, target);
	}
}
