package vibe.liteming.gensokyodanmaku.mixin.client;

import dev.xkmc.danmakuapi.content.virtual.ClientDanmakuCache;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.LinkedList;

/** Apply authoritative erasure before another frame can render the projectile. */
@Mixin(value = ClientDanmakuCache.class, remap = false)
public abstract class ClientDanmakuCacheMixin implements vibe.liteming.gensokyodanmaku.content.entity.danmaku.LaserProjectionAccess,
		vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuErasureAccess,
		vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuMotionAccess {

	@Shadow @Final private LinkedList<SimplifiedProjectile> all;
	@Shadow @Final private Int2ObjectOpenHashMap<SimplifiedProjectile> map;
	@Shadow @Final private Level level;
	@Unique private static final long GD_PENDING_TICKS = 200L;
	@Unique private final Int2LongOpenHashMap gensokyoDanmaku$erasedIds = new Int2LongOpenHashMap();
	@Unique private final Int2ObjectOpenHashMap<GdPendingLaserProjection> gensokyoDanmaku$pendingProjections = new Int2ObjectOpenHashMap<>();

	public record GdPendingLaserProjection(double wallDistance, long expiresAt) {}

	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void gensokyoDanmaku$guardSpawn(SimplifiedProjectile projectile, CallbackInfo ci) {
		long now = level.getGameTime();
		long expires = gensokyoDanmaku$erasedIds.getOrDefault(projectile.getId(), Long.MIN_VALUE);
		if (expires != Long.MIN_VALUE) {
			if (expires >= now) {
				projectile.markErased(false);
				ci.cancel();
				return;
			}
			gensokyoDanmaku$erasedIds.remove(projectile.getId());
		}
		// Repeated spawn data must not introduce a second local object with the
		// same ID; trajectory corrections have a dedicated packet.
		if (map.containsKey(projectile.getId())) ci.cancel();
	}

	@Inject(method = "add", at = @At("TAIL"))
	private void gensokyoDanmaku$restoreProjection(SimplifiedProjectile projectile, CallbackInfo ci) {
		var projection = gensokyoDanmaku$pendingProjections.remove(projectile.getId());
		if (projection != null && projection.expiresAt() >= level.getGameTime()
				&& projectile instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity laser) {
			laser.applyWallProjection(projection.wallDistance());
		}
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void gensokyoDanmaku$expirePendingState(CallbackInfo ci) {
		long now = level.getGameTime();
		gensokyoDanmaku$erasedIds.int2LongEntrySet().removeIf(entry -> entry.getLongValue() < now);
		gensokyoDanmaku$pendingProjections.int2ObjectEntrySet().removeIf(entry -> entry.getValue().expiresAt() < now);
	}

	@Unique
	private void gensokyoDanmaku$rememberErase(int id) {
		gensokyoDanmaku$erasedIds.put(id, level.getGameTime() + GD_PENDING_TICKS);
		gensokyoDanmaku$pendingProjections.remove(id);
	}

	@Override
	public void gensokyoDanmaku$resetMotion(vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuMotionToClient.Reset reset) {
		if (map.get(reset.id()) instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity bullet)
			bullet.applyMotionReset(reset);
	}

	@Override
	public void gensokyoDanmaku$applyLaserProjection(int id, double wallDistance) {
		if (map.get(id) instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity laser) {
			laser.applyWallProjection(wallDistance);
		} else {
			gensokyoDanmaku$pendingProjections.put(id,
					new GdPendingLaserProjection(wallDistance, level.getGameTime() + GD_PENDING_TICKS));
		}
	}

	@Override
	public void gensokyoDanmaku$eraseBatch(int[] ids, boolean kill) {
		var removed = new it.unimi.dsi.fastutil.ints.IntOpenHashSet(ids);
		for (int id : ids) {
			gensokyoDanmaku$rememberErase(id);
			var projectile = map.remove(id);
			if (projectile != null) projectile.markErased(kill);
		}
		// LinkedList.remove per ID is quadratic during a large Bomb/clear.
		all.removeIf(projectile -> removed.contains(projectile.getId()));
	}

	@Inject(method = "erase", at = @At("HEAD"), cancellable = true)
	private void gensokyoDanmaku$eraseImmediately(int id, boolean kill, CallbackInfo ci) {
		gensokyoDanmaku$rememberErase(id);
		var projectile = map.remove(id);
		if (projectile != null) {
			all.remove(projectile);
			projectile.markErased(kill);
		}
		// A client may have expired it already; repeated erasures are harmless.
		ci.cancel();
	}
}
