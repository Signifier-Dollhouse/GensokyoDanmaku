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
		if (renderer instanceof vibe.liteming.gensokyodanmaku.client.render.danmaku.ItemBulletRenderer<?> bulletRenderer
				&& entity instanceof dev.xkmc.danmakuapi.content.entity.ItemBulletEntity itemBullet
				&& (entity instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity bullet
				&& bullet.hasCustomTint() || itemBullet.getItem().getItem() instanceof dev.xkmc.danmakuapi.content.item.DanmakuItem item
				&& item.type instanceof vibe.liteming.gensokyodanmaku.init.registrate.GDMBullets.Shape)) {
			int tint = bulletRenderer.renderTint(entity, color);
			double alpha = (tint >>> 24) * Math.clamp(renderer.fading(entity), 0, 1);
			if (display == DisplayType.ADDITIVE) {
				int red = (int) ((tint >> 16 & 255) * alpha / 255);
				int green = (int) ((tint >> 8 & 255) * alpha / 255);
				int blue = (int) ((tint & 255) * alpha / 255);
				cir.setReturnValue(0xff000000 | red << 16 | green << 8 | blue);
			} else cir.setReturnValue((int) alpha << 24 | tint & 0xffffff);
			return;
		}
		// The API interprets zero as "skip fading", which makes fully hidden GD bullets opaque.
		if (renderer.fading(entity) <= 0) cir.setReturnValue(display == DisplayType.ADDITIVE ? 0xff000000 : color & 0xffffff);
	}
}
