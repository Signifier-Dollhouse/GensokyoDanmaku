package vibe.liteming.gensokyodanmaku.events;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.data.YHLangData;

/** YH combat sleep/recovery rules, adapted to the post-vanilla 1.21 sleep check. */
@EventBusSubscriber(modid = GensokyoDanmaku.MODID)
public final class CombatSleepHandlers {

	private static final Set<UUID> RESTORE_COMBAT_AFTER_SLEEP = new HashSet<>();

	private CombatSleepHandlers() {}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public static void onSleep(CanPlayerSleepEvent event) {
		Player player = event.getEntity();
		var cap = GrazeCapability.HOLDER.get(player);
		if (!cap.isInDanmakuCombat()) return;
		if (!GrazeHelper.isManualCombatMode()) {
			event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
			player.displayClientMessage(YHLangData.STG_NO_SLEEP.get(), true);
		} else if (event.getProblem() == null) {
			// Unlike 1.20's entry event, this event includes vanilla's failure result.
			// A failed bed interaction must not exit combat or schedule a restoration.
			RESTORE_COMBAT_AFTER_SLEEP.add(player.getUUID());
			cap.clearCombatState(true);
		}
	}

	@SubscribeEvent
	public static void onWakeUp(PlayerWakeUpEvent event) {
		Player player = event.getEntity();
		if (player.level().isClientSide()) return;
		var cap = GrazeCapability.HOLDER.get(player);
		if (!event.wakeImmediately()) cap.topUpResourcesToDefault();
		if (RESTORE_COMBAT_AFTER_SLEEP.remove(player.getUUID())) {
			cap.setForcedDanmakuCombat(true, false);
		}
		cap.sync();
	}

	@SubscribeEvent
	public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
		RESTORE_COMBAT_AFTER_SLEEP.remove(event.getEntity().getUUID());
	}

	@SubscribeEvent
	public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
		RESTORE_COMBAT_AFTER_SLEEP.remove(event.getEntity().getUUID());
	}

	@SubscribeEvent
	public static void onClone(PlayerEvent.Clone event) {
		RESTORE_COMBAT_AFTER_SLEEP.remove(event.getOriginal().getUUID());
	}

	@SubscribeEvent
	public static void onServerStopping(ServerStoppingEvent event) {
		RESTORE_COMBAT_AFTER_SLEEP.clear();
	}
}
