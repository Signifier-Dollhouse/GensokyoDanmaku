package dev.xkmc.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.danmakuapi.content.virtual.DanmakuManager;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;

public class VirtualDanmakuHolder {

	private final ArrayList<SimplifiedProjectile> allDanmakus = new ArrayList<>();
	private ArrayList<SimplifiedProjectile> temp;
	private final ArrayList<SimplifiedProjectile> toBeSent = new ArrayList<>();
	private boolean removeDanmaku = false;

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
		return allDanmakus.size();
	}

	public void transferTo(VirtualDanmakuHolder destination) {
		if (destination == this) throw new IllegalArgumentException("Cannot transfer to self");
		destination.allDanmakus.addAll(allDanmakus);
		if (temp != null) {
			destination.allDanmakus.addAll(temp);
			temp.clear();
		}
		destination.toBeSent.addAll(toBeSent);
		allDanmakus.clear();
		toBeSent.clear();
		removeDanmaku = true;
	}

	public void tickDanmaku(LivingEntity trackingHost, LivingEntity preheatEntity) {
		if (!(trackingHost.level() instanceof ServerLevel)) return;
		removeDanmaku = false;
		temp = new ArrayList<>();
		for (var danmaku : allDanmakus) {
			if (removeDanmaku) break;
			danmaku.tick();
		}
		if (!removeDanmaku) {
			int w = 0;
			for (int i = 0; i < allDanmakus.size(); i++) {
				var danmaku = allDanmakus.get(i);
				if (danmaku.isValid()) {
					if (w != i) allDanmakus.set(w, danmaku);
					w++;
				} else {
					danmaku.poof();
				}
			}
			while (allDanmakus.size() > w) allDanmakus.remove(allDanmakus.size() - 1);
		}
		if (temp != null) {
			allDanmakus.addAll(temp);
			temp = null;
		}
		if (!toBeSent.isEmpty()) {
			DanmakuManager.send(trackingHost, toBeSent);
			toBeSent.clear();
		}
	}

	public void erase(LivingEntity trackingHost, Player player) {
		for (var danmaku : allDanmakus) {
			DanmakuManager.erase(trackingHost, danmaku, true);
		}
		allDanmakus.clear();
		if (temp != null) temp.clear();
		toBeSent.clear();
		removeDanmaku = true;
	}

	public void cleanup(LivingEntity trackingHost) {
		for (var danmaku : allDanmakus) {
			DanmakuManager.erase(trackingHost, danmaku, false);
		}
		allDanmakus.clear();
		if (temp != null) temp.clear();
		toBeSent.clear();
		removeDanmaku = true;
	}

	public boolean isEmpty() {
		return allDanmakus.isEmpty() && (temp == null || temp.isEmpty());
	}

	private final dev.xkmc.fastprojectileapi.collision.UserCacheHolder entityCache = new dev.xkmc.fastprojectileapi.collision.UserCacheHolder();

	public dev.xkmc.fastprojectileapi.collision.UserCacheHolder entityCache() {
		return entityCache;
	}

	public int eraseAllDanmakuAndCount(LivingEntity trackingHost, Player player) {
		int count = allDanmakus.size() + (temp == null ? 0 : temp.size());
		erase(trackingHost, player);
		return count;
	}

	public boolean eraseProjectile(LivingEntity trackingHost, SimplifiedProjectile projectile, boolean kill) {
		boolean found = allDanmakus.remove(projectile) || (temp != null && temp.remove(projectile));
		if (found) {
			DanmakuManager.erase(trackingHost, projectile, kill);
		}
		return found;
	}

	public int eraseDanmakuInRadius(LivingEntity trackingHost, net.minecraft.world.phys.Vec3 center, double radius, Player player) {
		double r2 = radius * radius;
		int count = 0;
		var it = allDanmakus.iterator();
		while (it.hasNext()) {
			var d = it.next();
			if (d.position().distanceToSqr(center) <= r2) {
				DanmakuManager.erase(trackingHost, d, true);
				it.remove();
				count++;
			}
		}
		return count;
	}
}
