package vibe.liteming.gensokyodanmaku.content.spell.client;

import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.spell.item.SpellContainer;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.MobSpellDriver;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.MobSpellManager;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.Mob;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.EntitySpellProxyEntity;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType;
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
		if (!(viewer.level() instanceof ServerLevel level)) return;
		GrazeCapability capability = GrazeCapability.HOLDER.get(viewer);
		List<ActiveSpellHudToClient.Entry> entries = new ArrayList<>();
		Set<Integer> hosts = new HashSet<>();
		addPlayerSpell(entries, hosts, viewer, false, true);

		for (LivingEntity opponent : capability.snapshotOpponents().entities()) {
			if (opponent instanceof ServerPlayer player) {
				addPlayerSpell(entries, hosts, player, true, false);
			} else {
				addMobSpell(entries, hosts, opponent);
			}
		}

        AABB area = AABB.ofSize(viewer.position(), 256, 256, 256);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area)) {
            var driver = MobSpellManager.getDriver(entity);
            if (driver != null && driver.targetEntity() == viewer) addMobSpell(entries, hosts, entity);
        }
        for (EntitySpellProxyEntity proxy : level.getEntitiesOfClass(EntitySpellProxyEntity.class, area)) {
            var runtime = proxy.getSpellRuntime();
            if (proxy.isFinished() || runtime == null || !runtime.isSpellHudVisible()
                    || runtime.getDefinition().itemForm.cardType() == SpellCardType.NON_SPELL) continue;
            LivingEntity owner = proxy.owner();
            boolean own = owner == viewer;
            boolean hostile = !own && (owner instanceof ServerPlayer other
                    ? capability.hasPlayerOpponent(other.getUUID()) || capability.isForcedDanmakuCombat()
                    : proxy.targetEntity() == viewer || owner instanceof Mob mob && mob.getTarget() == viewer
                            || owner != null && capability.isInSession(owner.getUUID()));
            if ((!own && !hostile) || !hosts.add(proxy.getId())) continue;
            var definition = runtime.getDefinition();
            entries.add(new ActiveSpellHudToClient.Entry(proxy.getId(), definition.id.toString(),
                    definition.display.name(), hostile, own, runtime.getSpellTitleId(), runtime.getSpellTitlePresentation()));
        }

		GensokyoDanmaku.HANDLER.toClientPlayer(new ActiveSpellHudToClient(entries), viewer);
	}

	private static void addPlayerSpell(List<ActiveSpellHudToClient.Entry> entries, Set<Integer> hosts,
			ServerPlayer player, boolean hostile, boolean own) {
		SpellContainer.ActiveSpellInfo info = SpellContainer.activeSpellInfo(player);
        if (info == null || !hosts.add(player.getId())) return;
		entries.add(new ActiveSpellHudToClient.Entry(player.getId(), info.id().toString(),
				info.displayName(), hostile, own, info.titleId(), info.presentation()));
	}

	private static void addMobSpell(List<ActiveSpellHudToClient.Entry> entries, Set<Integer> hosts,
			LivingEntity entity) {
		MobSpellDriver driver = MobSpellManager.getDriver(entity);
		if (driver == null || !driver.isActive() || driver.getSpellRuntime() == null
				|| !driver.getSpellRuntime().isSpellHudVisible()
                || driver.getDefinition().itemForm.cardType() == SpellCardType.NON_SPELL
                || !hosts.add(entity.getId())) return;
		var runtime = driver.getSpellRuntime();
		entries.add(new ActiveSpellHudToClient.Entry(entity.getId(), driver.getDefinition().id.toString(),
				driver.getDefinition().display.name(), true, false,
				runtime.getSpellTitleId(), runtime.getSpellTitlePresentation()));
	}
}
