package vibe.liteming.gensokyodanmaku.content.spell.runtime;

import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = GensokyoDanmaku.MODID)
public final class MobSpellManager {

	private static final Map<UUID, MobSpellDriver> ACTIVE_DRIVERS = new ConcurrentHashMap<>();

	private MobSpellManager() {}

	public static void setSpell(LivingEntity entity, SpellDefinition definition) {
		MobSpellDriver old = ACTIVE_DRIVERS.get(entity.getUUID());
		if (old != null) {
			old.switchSpell(definition);
			return;
		}
		MobSpellDriver driver = new MobSpellDriver(entity, definition);
		ACTIVE_DRIVERS.put(entity.getUUID(), driver);
	}

	public static void stopSpell(LivingEntity entity) {
		MobSpellDriver old = ACTIVE_DRIVERS.remove(entity.getUUID());
		if (old != null) {
			old.stop();
		}
	}

	@Nullable
	public static MobSpellDriver getDriver(LivingEntity entity) {
		return ACTIVE_DRIVERS.get(entity.getUUID());
	}

	public static boolean hasActiveSpell(LivingEntity entity) {
		MobSpellDriver driver = ACTIVE_DRIVERS.get(entity.getUUID());
		return driver != null && driver.isActive();
	}

	public static void stopSpell(LivingEntity entity, boolean eraseProjectiles) {
		if (eraseProjectiles) {
			stopSpell(entity);
		} else {
			MobSpellDriver driver = ACTIVE_DRIVERS.get(entity.getUUID());
			if (driver != null) driver.stop(false);
		}
	}

	public static void clearAll() {
		for (MobSpellDriver driver : ACTIVE_DRIVERS.values()) {
			driver.stop();
		}
		ACTIVE_DRIVERS.clear();
	}

	@SubscribeEvent
	public static void onServerTick(ServerTickEvent.Post event) {
		if (ACTIVE_DRIVERS.isEmpty()) return;
		var it = ACTIVE_DRIVERS.entrySet().iterator();
		while (it.hasNext()) {
			var entry = it.next();
			MobSpellDriver driver = entry.getValue();
			if (!driver.tick()) {
				it.remove();
			}
		}
	}

	@SubscribeEvent
	public static void onLivingDeath(LivingDeathEvent event) {
		stopSpell(event.getEntity());
	}

	@SubscribeEvent
	public static void onServerStopping(ServerStoppingEvent event) {
		clearAll();
	}
}
