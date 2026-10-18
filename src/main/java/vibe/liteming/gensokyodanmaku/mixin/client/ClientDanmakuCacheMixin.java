package vibe.liteming.gensokyodanmaku.mixin.client;

import dev.xkmc.danmakuapi.content.virtual.ClientDanmakuCache;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.LinkedList;

/** Apply authoritative erasure before another frame can render the projectile. */
@Mixin(value = ClientDanmakuCache.class, remap = false)
public abstract class ClientDanmakuCacheMixin implements vibe.liteming.gensokyodanmaku.content.entity.danmaku.LaserProjectionAccess {

	@Shadow @Final private LinkedList<SimplifiedProjectile> all;
	@Shadow @Final private Int2ObjectOpenHashMap<SimplifiedProjectile> map;

	@Override
	public void gensokyoDanmaku$applyLaserProjection(int id, double wallDistance) {
		if (map.get(id) instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity laser) {
			laser.applyWallProjection(wallDistance);
		}
	}

	@Inject(method = "erase", at = @At("HEAD"), cancellable = true)
	private void gensokyoDanmaku$eraseImmediately(int id, boolean kill, CallbackInfo ci) {
		var projectile = map.remove(id);
		if (projectile != null) {
			all.remove(projectile);
			projectile.markErased(kill);
		}
		// A client may have expired it already; repeated erasures are harmless.
		ci.cancel();
	}
}
