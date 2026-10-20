package vibe.liteming.gensokyodanmaku.mixin;

import dev.xkmc.danmakuapi.api.GrazeHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;

/** Applies GD's player-danmaku targeting policy to Danmaku API projectiles. */
@Mixin(value = GrazeHelper.class, remap = false)
public abstract class DanmakuApiGrazeHelperMixin {

	@Inject(method = "shouldPlayerHurt", at = @At("HEAD"), cancellable = true, remap = false)
	private static void gd$applyPlayerTargetPolicy(Player player, LivingEntity target,
			CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(GrazeCapability.HOLDER.get(player).canPlayerDanmakuHit(target));
	}
}
