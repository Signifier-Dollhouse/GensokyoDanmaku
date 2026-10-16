package dev.xkmc.gensokyodanmaku.content.spell.client;

import dev.xkmc.gensokyodanmaku.content.capability.GrazeCapability;
import dev.xkmc.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Builds the per-viewer active spell snapshot. */
public final class ActiveSpellHudService {

	private static final double RANGE = 128.0;

	private ActiveSpellHudService() {
	}

	public static void sync(ServerPlayer viewer) {
		if (!(viewer.level() instanceof ServerLevel level)) return;
		GrazeCapability capability = GrazeCapability.HOLDER.get(viewer);
		List<ActiveSpellHudToClient.Entry> entries = new ArrayList<>();
		Set<Integer> hosts = new HashSet<>();

		for (LivingEntity opponent : capability.snapshotOpponents().entities()) {
			if (opponent instanceof ServerPlayer player) {
				addPlayerSpell(entries, hosts, player, true, false);
			}
		}

		GensokyoDanmaku.HANDLER.toClientPlayer(new ActiveSpellHudToClient(entries), viewer);
	}

	private static void addPlayerSpell(List<ActiveSpellHudToClient.Entry> entries, Set<Integer> hosts,
			ServerPlayer player, boolean hostile, boolean own) {
		if (hosts.add(player.getId())) {
			entries.add(new ActiveSpellHudToClient.Entry(player.getId(), "spell",
					player.getScoreboardName(), hostile, own));
		}
	}
}
