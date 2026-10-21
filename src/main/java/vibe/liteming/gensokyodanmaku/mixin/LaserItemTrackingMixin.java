package vibe.liteming.gensokyodanmaku.mixin;

import dev.xkmc.danmakuapi.content.item.LaserItem;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.spell.item.SpellContainer;

/** Laser item output belongs to the same YH cleanup domain as thrown bullets. */
@Mixin(value = LaserItem.class, remap = false)
public abstract class LaserItemTrackingMixin {

	@Redirect(method = "spawnLaser", at = @At(value = "INVOKE",
			target = "Ldev/xkmc/danmakuapi/content/spell/item/SpellContainer;track(Lnet/minecraft/server/level/ServerPlayer;Ldev/xkmc/fastprojectileapi/entity/SimplifiedProjectile;)V",
			remap = false), remap = false)
	private static void gd$trackShot(ServerPlayer player, SimplifiedProjectile projectile) {
		SpellContainer.track(player, projectile, GrazeCapability.HOLDER.get(player).isInDanmakuCombat());
	}
}
