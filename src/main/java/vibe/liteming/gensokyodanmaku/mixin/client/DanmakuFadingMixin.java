package vibe.liteming.gensokyodanmaku.mixin.client;

import dev.xkmc.danmakuapi.content.render.DanmakuRenderStates;
import dev.xkmc.danmakuapi.content.render.DisplayType;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.fastprojectileapi.render.ProjectileRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DanmakuRenderStates.class, remap = false)
public abstract class DanmakuFadingMixin {
	@Inject(method = "fading", at = @At("HEAD"), cancellable = true)
	private static void gd$zeroOpacity(DisplayType display, int color, ProjectileRenderer<?> renderer,
			SimplifiedProjectile entity, CallbackInfoReturnable<Integer> cir) {
		// The API interprets zero as "skip fading", which makes fully hidden GD bullets opaque.
		if (renderer.fading(entity) <= 0) cir.setReturnValue(display == DisplayType.ADDITIVE ? 0xff000000 : color & 0xffffff);
	}
}
