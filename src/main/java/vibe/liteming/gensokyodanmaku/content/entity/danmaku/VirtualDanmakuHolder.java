package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.world.level.ChunkPos;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

public class VirtualDanmakuHolder {

	private final ArrayList<SimplifiedProjectile> allDanmakus = new ArrayList<>();
	private ArrayList<SimplifiedProjectile> temp;
	private final ArrayList<SimplifiedProjectile> toBeSent = new ArrayList<>();
	private boolean removeDanmaku = false;
	private boolean ticking;
	private final IntArrayList erased = new IntArrayList();
	private final IntArrayList killed = new IntArrayList();

	public boolean shoot(Entity danmaku) {
		if (danmaku instanceof SimplifiedProjectile proj) {
			if (temp != null) temp.add(proj);
			else allDanmakus.add(proj);
			toBeSent.add(proj);
			return true;
		}
		return false;
	}

	public int activeProjectileCount() {
		return allDanmakus.size() + (temp == null ? 0 : temp.size());
	}

	/** Snapshot used by server-side integrations such as camera capture. */
	public List<SimplifiedProjectile> snapshot() {
		if (temp == null || temp.isEmpty()) return List.copyOf(allDanmakus);
		var result = new ArrayList<SimplifiedProjectile>(allDanmakus.size() + temp.size());
		result.addAll(allDanmakus);
		result.addAll(temp);
		return List.copyOf(result);
	}

	/** Drops packets queued for the next virtual tick after an authoritative clear. */
	public void clearSentQueue() {
		toBeSent.clear();
	}

	public void transferTo(VirtualDanmakuHolder destination) {
		if (destination == this) throw new IllegalArgumentException("Cannot transfer to self");
		for (var projectile : allDanmakus) RetainedDanmakuOwner.retain(projectile);
		destination.allDanmakus.addAll(allDanmakus);
		if (temp != null) {
			for (var projectile : temp) RetainedDanmakuOwner.retain(projectile);
			destination.allDanmakus.addAll(temp);
			temp.clear();
		}
		destination.toBeSent.addAll(toBeSent);
		allDanmakus.clear();
		toBeSent.clear();
		removeDanmaku = true;
	}

	public void tickDanmaku(LivingEntity trackingHost, LivingEntity preheatEntity) {
		if (!(trackingHost.level() instanceof ServerLevel level)) return;
		removeDanmaku = false;
		ticking = true;
		try {
			// Build the collision snapshot once for this virtual holder before any
			// projectile ticks.  YH's ParallelTicker preheats the same cache and the
			// GD flight collectors consume it through EntityCachingUser.  Leaving it
			// cold makes every bullet fall back to EntityStorageCache.get(level),
			// which both regresses the migrated performance path and can observe a
			// different entity set while a large batch is being resolved.
			if (preheatEntity != null) entityCache.get(level, preheatEntity);
			// Spawn must reach the client before any collision can erase this batch.
			flushSpawns(trackingHost);
			temp = new ArrayList<>();
			// Hit callbacks may clear/remove projectiles (miss, Bomb or defeat).
			// An iterator would fail before its body could observe removeDanmaku.
			for (int i = 0; !removeDanmaku && i < allDanmakus.size();) {
				var danmaku = allDanmakus.get(i);
				// Virtual projectiles bypass ServerLevel's entity tick wrapper. Match
				// ClientDanmakuCache: movers, lifetime and laser phases use this age.
				danmaku.setOldPosAndRot();
				++danmaku.tickCount;
				danmaku.tick();
				if (i < allDanmakus.size() && allDanmakus.get(i) == danmaku) i++;
			}
			if (!removeDanmaku) {
				LaserProjectionToClient.send(trackingHost, allDanmakus);
				int w = 0;
				for (int i = 0; i < allDanmakus.size(); i++) {
					var danmaku = allDanmakus.get(i);
					if (danmaku.isValid()) {
						if (w != i) allDanmakus.set(w, danmaku);
						w++;
					} else {
						danmaku.poof();
						sendErasure(trackingHost, danmaku, false);
					}
				}
				while (allDanmakus.size() > w) allDanmakus.remove(allDanmakus.size() - 1);
			}
			if (temp != null) {
				allDanmakus.addAll(temp);
				temp = null;
			}
			flushSpawns(trackingHost);
			DanmakuMotionToClient.send(trackingHost, allDanmakus);
		} finally {
			ticking = false;
			flushErases(trackingHost);
		}
	}

	private void flushSpawns(LivingEntity host) {
		if (toBeSent.isEmpty()) return;
		// A callback may generate and immediately erase a projectile in the same tick.
		toBeSent.removeIf(p -> !p.isValid());
		DanmakuNetwork.send(host, toBeSent);
		toBeSent.clear();
	}

	private void sendErasure(LivingEntity host, SimplifiedProjectile projectile, boolean kill) {
		// Also invalidate the server object: the projectile currently executing a
		// hit callback must not run its trail after a Bomb clears the holder.
		projectile.markErased(kill);
		var ids = kill ? killed : erased;
		ids.add(projectile.getId());
		if (ids.size() >= DanmakuNetwork.MAX_PER_PACKET) flushErases(host);
	}

	private void flushErases(LivingEntity host) {
		if (!(host.level() instanceof ServerLevel level)) return;
		if (erased.isEmpty() && killed.isEmpty()) return;
		var viewers = level.getChunkSource().chunkMap.getPlayers(new ChunkPos(host.blockPosition()), false);
		if (!erased.isEmpty()) {
			var packet = new BatchEraseDanmakuToClient(erased.toIntArray(), false);
			for (var player : viewers) GensokyoDanmaku.HANDLER.toClientPlayer(packet, player);
			erased.clear();
		}
		if (!killed.isEmpty()) {
			var packet = new BatchEraseDanmakuToClient(killed.toIntArray(), true);
			for (var player : viewers) GensokyoDanmaku.HANDLER.toClientPlayer(packet, player);
			killed.clear();
		}
	}

	public void erase(LivingEntity trackingHost, Player player) {
		int write = 0;
		for (int i = 0; i < allDanmakus.size(); i++) {
			var danmaku = allDanmakus.get(i);
			if (shouldErase(danmaku, player)) eraseFor(trackingHost, danmaku, player);
			else allDanmakus.set(write++, danmaku);
		}
		allDanmakus.subList(write, allDanmakus.size()).clear();
		if (temp != null) {
			int tempWrite = 0;
			for (var projectile : temp) {
				if (shouldErase(projectile, player)) eraseFor(trackingHost, projectile, player);
				else temp.set(tempWrite++, projectile);
			}
			temp.subList(tempWrite, temp.size()).clear();
		}
		toBeSent.removeIf(projectile -> shouldErase(projectile, player));
		removeDanmaku = true;
		flushErases(trackingHost);
	}

	public void cleanup(LivingEntity trackingHost) {
		for (var danmaku : allDanmakus) {
			sendErasure(trackingHost, danmaku, false);
		}
		allDanmakus.clear();
		if (temp != null) {
			for (var projectile : temp) sendErasure(trackingHost, projectile, false);
			temp.clear();
		}
		toBeSent.clear();
		removeDanmaku = true;
		flushErases(trackingHost);
	}

	public boolean isEmpty() {
		return allDanmakus.isEmpty() && (temp == null || temp.isEmpty());
	}

	private final dev.xkmc.fastprojectileapi.collision.UserCacheHolder entityCache = new dev.xkmc.fastprojectileapi.collision.UserCacheHolder();

	public dev.xkmc.fastprojectileapi.collision.UserCacheHolder entityCache() {
		return entityCache;
	}

	public int eraseAllDanmakuAndCount(LivingEntity trackingHost, Player player) {
		int count = 0;
		for (var projectile : allDanmakus) if (shouldErase(projectile, player)) count++;
		if (temp != null) for (var projectile : temp) if (shouldErase(projectile, player)) count++;
		erase(trackingHost, player);
		return count;
	}

	public boolean eraseProjectile(LivingEntity trackingHost, SimplifiedProjectile projectile, boolean kill) {
		boolean found = allDanmakus.remove(projectile) || (temp != null && temp.remove(projectile));
		if (found) {
			toBeSent.remove(projectile);
			sendErasure(trackingHost, projectile, kill);
			if (!ticking) flushErases(trackingHost);
		}
		return found;
	}

	public int eraseDanmakuInRadius(LivingEntity trackingHost, net.minecraft.world.phys.Vec3 center, double radius, Player player) {
		double r2 = radius * radius;
		int count = 0;
		var it = allDanmakus.iterator();
		while (it.hasNext()) {
			var d = it.next();
			if (d.position().distanceToSqr(center) <= r2 && shouldErase(d, player)) {
				eraseFor(trackingHost, d, player);
				it.remove();
				count++;
			}
		}
		if (!ticking) flushErases(trackingHost);
		return count;
	}

	private boolean shouldErase(SimplifiedProjectile projectile, Player player) {
		return player == null || projectile.getOwner() != player;
	}

	/**
	 * Apply YH's player-scoped erase semantics while retaining GD's host-aware
	 * batch transport.  A player never erases its own projectiles; this matters
	 * for bomb/clear paths that iterate a mixed holder.  A null player means an
	 * authoritative full clear and always kills the projectile.
	 */
	private void eraseFor(LivingEntity trackingHost, SimplifiedProjectile projectile, Player player) {
		sendErasure(trackingHost, projectile, true);
	}
}
