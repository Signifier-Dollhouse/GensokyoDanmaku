package vibe.liteming.gensokyodanmaku.mixin;

import dev.xkmc.danmakuapi.content.item.DanmakuItem;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.spell.item.SpellContainer;

/** Preserve YH's combat/ambient ownership for loose item shots. */
@Mixin(value = DanmakuItem.class, remap = false)
public abstract class DanmakuItemTrackingMixin {

	@Redirect(method = "spawnBullet", at = @At(value = "INVOKE",
			target = "Ldev/xkmc/danmakuapi/content/spell/item/SpellContainer;track(Lnet/minecraft/server/level/ServerPlayer;Ldev/xkmc/fastprojectileapi/entity/SimplifiedProjectile;)V",
			remap = false), remap = false)
	private static void gd$trackShot(ServerPlayer player, SimplifiedProjectile projectile) {
		SpellContainer.track(player, projectile, GrazeCapability.HOLDER.get(player).isInDanmakuCombat());
	}
}
