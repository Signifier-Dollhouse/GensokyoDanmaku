package vibe.liteming.gensokyodanmaku.mixin.client;

import dev.xkmc.danmakuapi.content.item.LaserItem;
import dev.xkmc.danmakuapi.content.render.DoubleLayerLaserType;
import dev.xkmc.fastprojectileapi.render.RenderableProjectileType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vibe.liteming.gensokyodanmaku.client.render.danmaku.CylinderLaserType;
import vibe.liteming.gensokyodanmaku.client.render.danmaku.PencilLayerLaserType;

/** Replace only the API's default art, before its client setup freezes the batch holders. */
@Mixin(value = LaserItem.class, remap = false)
public abstract class LaserItemRenderMixin {

	@Inject(method = "buildRenderer", at = @At("RETURN"), cancellable = true)
	private void gd$laserArt(CallbackInfoReturnable<RenderableProjectileType<?, ?>> cir) {
		if (cir.getReturnValue() instanceof DoubleLayerLaserType type) {
			cir.setReturnValue(new CylinderLaserType(type.inner(), type.outer(), type.color()));
		} else if (cir.getReturnValue() instanceof dev.xkmc.danmakuapi.content.render.PencilLayerLaserType type) {
			cir.setReturnValue(new PencilLayerLaserType(type.inner(), type.outer(), type.color()));
		}
	}
}
