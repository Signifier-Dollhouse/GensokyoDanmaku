package vibe.liteming.gensokyodanmaku.mixin;

import dev.xkmc.danmakuapi.api.GrazeHelper;
import dev.xkmc.fastprojectileapi.entity.GrazingEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;

/** Routes the API's graze, targeting and ordinary item-fire hooks into GD combat state. */
@Mixin(value = GrazeHelper.class, remap = false)
public abstract class DanmakuApiGrazeHelperMixin {

	@Inject(method = "graze", at = @At("HEAD"), cancellable = true, remap = false)
	private static void gd$graze(Player player, GrazingEntity projectile, CallbackInfo ci) {
		vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper.graze(player, projectile);
		ci.cancel();
	}

	@Inject(method = "forbidDanmaku", at = @At("HEAD"), cancellable = true, remap = false)
	private static void gd$forbidItemFire(Player player, CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper.forbidItemDanmaku(player));
	}

	@Inject(method = "shouldPlayerHurt", at = @At("HEAD"), cancellable = true, remap = false)
	private static void gd$applyPlayerTargetPolicy(Player player, LivingEntity target,
			CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(GrazeCapability.HOLDER.get(player).canPlayerDanmakuHit(target));
	}
}
