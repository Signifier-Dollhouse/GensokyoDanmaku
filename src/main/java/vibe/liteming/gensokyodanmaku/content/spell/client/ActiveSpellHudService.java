package vibe.liteming.gensokyodanmaku.content.spell.client;

import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.spell.item.SpellContainer;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.MobSpellDriver;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.MobSpellManager;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Builds the per-viewer active spell snapshot. */
public final class ActiveSpellHudService {

	private ActiveSpellHudService() {
	}

	public static void sync(ServerPlayer viewer) {
		if (viewer.level().isClientSide()) return;
		GrazeCapability capability = GrazeCapability.HOLDER.get(viewer);
		List<ActiveSpellHudToClient.Entry> entries = new ArrayList<>();
		Set<Integer> hosts = new HashSet<>();

		for (LivingEntity opponent : capability.snapshotOpponents().entities()) {
			if (opponent instanceof ServerPlayer player) {
				addPlayerSpell(entries, hosts, player, true, false);
			} else {
				addMobSpell(entries, hosts, opponent);
			}
		}

		GensokyoDanmaku.HANDLER.toClientPlayer(new ActiveSpellHudToClient(entries), viewer);
	}

	private static void addPlayerSpell(List<ActiveSpellHudToClient.Entry> entries, Set<Integer> hosts,
			ServerPlayer player, boolean hostile, boolean own) {
		if (!hosts.add(player.getId())) return;
		SpellContainer.ActiveSpellInfo info = SpellContainer.activeSpellInfo(player);
		if (info == null) {
			entries.add(new ActiveSpellHudToClient.Entry(player.getId(), "spell",
					player.getScoreboardName(), hostile, own));
			return;
		}
		entries.add(new ActiveSpellHudToClient.Entry(player.getId(), info.id().toString(),
				info.displayName(), hostile, own, info.titleId(), info.presentation()));
	}

	private static void addMobSpell(List<ActiveSpellHudToClient.Entry> entries, Set<Integer> hosts,
			LivingEntity entity) {
		MobSpellDriver driver = MobSpellManager.getDriver(entity);
		if (driver == null || !driver.isActive() || driver.getSpellRuntime() == null
				|| !hosts.add(entity.getId())) return;
		var runtime = driver.getSpellRuntime();
		entries.add(new ActiveSpellHudToClient.Entry(entity.getId(), driver.getDefinition().id.toString(),
				driver.getDefinition().display.name(), true, false,
				runtime.getSpellTitleId(), runtime.getSpellTitlePresentation()));
	}
}
