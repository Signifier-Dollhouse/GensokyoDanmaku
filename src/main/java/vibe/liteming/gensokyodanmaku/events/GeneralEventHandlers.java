package vibe.liteming.gensokyodanmaku.events;

import vibe.liteming.gensokyodanmaku.content.spell.item.SpellContainer;
import vibe.liteming.gensokyodanmaku.content.spell.spellcircle.CustomSpellCircleStorage;
import vibe.liteming.gensokyodanmaku.content.spell.spellcircle.EntitySpellCircleManager;
import vibe.liteming.gensokyodanmaku.compat.stg.control.ClassicControlService;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuHostProxy;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.EntitySpellProxyEntity;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.MobSpellManager;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import dev.xkmc.danmakuapi.api.DanmakuDamageEvent;
import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.DanmakuEntityHelper;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = GensokyoDanmaku.MODID)
public class GeneralEventHandlers {

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public static void isolateDanmakuProxy(LivingIncomingDamageEvent event) {
		if (event.getEntity() instanceof DanmakuHostProxy
				|| vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellCasterProtection.blocks(event.getEntity(), event.getSource()))
			event.setCanceled(true);
	}

	/** Keep ordinary /yhspell hosts on the same on_damage hook as native Youkai entities. */
	@SubscribeEvent(priority = EventPriority.LOW)
	public static void dispatchSpellDamage(LivingDamageEvent.Pre event) {
		if (event.getEntity().level().isClientSide()
				|| event.getEntity() instanceof vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity) {
			return;
		}
		var driver = MobSpellManager.getDriver(event.getEntity());
		if (driver != null && driver.getSpellRuntime() != null) {
			if (event.getNewDamage() > 0) driver.onAttacked(event.getSource());
			driver.getSpellRuntime().hurt(driver, event.getSource(), event.getOriginalDamage());
			if (driver.hasSpellHealth()) {
				float incoming = event.getNewDamage();
				if (!Float.isFinite(incoming) || incoming <= 0) return;
				// Pre follows armor/magic reduction but precedes vanilla absorption.
				// Leave exactly the absorbed part in vanilla's damage container so
				// absorption hearts and their statistics are consumed once as usual.
				float absorbed = Math.min(incoming, Math.max(0, event.getEntity().getAbsorptionAmount()));
				float residual = driver.hurtSpell(event.getSource(), incoming - absorbed);
				event.setNewDamage(absorbed + residual);
			}
		}
	}

	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public static void isolateDanmakuProxy(LivingDeathEvent event) {
		if (event.getEntity() instanceof DanmakuHostProxy) event.setCanceled(true);
	}

	@SubscribeEvent
	public static void resolveDanmakuDamageType(DanmakuDamageEvent event) {
		DanmakuEntityHelper.ProjectileData data = DanmakuEntityHelper.get((net.minecraft.world.entity.Entity) event.getBullet());
		if (data != null && data.damageTypeOverride != null) {
			event.setSource(data.damageTypeOverride.resolve(event.getBullet()));
		}
	}

	@SubscribeEvent
	public static void onPlayerTick(PlayerTickEvent.Post event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			ClassicControlService.tick(player);
		}
	}

	@SubscribeEvent
	public static void onLevelTick(LevelTickEvent.Post event) {
		if (event.getLevel() instanceof ServerLevel level) {
			EntitySpellCircleManager.tickServerLevel(level);
		}
	}

	@SubscribeEvent
	public static void startTracking(PlayerEvent.StartTracking event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			EntitySpellCircleManager.syncToPlayer(event.getTarget(), player);
			if (event.getTarget() instanceof EntitySpellProxyEntity proxy) proxy.syncSpellStateToPlayer(player);
			if (event.getTarget() instanceof LivingEntity living) {
				vibe.liteming.gensokyodanmaku.content.effect.BeatenMobState.syncToPlayer(living, player);
				var driver = MobSpellManager.getDriver(living);
				if (driver != null) driver.syncSpellStateToPlayer(player);
			}
		}
	}

	@SubscribeEvent
	public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			ClassicControlService.reset(player);
			CustomSpellCircleStorage.syncAllToPlayer(player);
			// Pre-migration pickups were never acknowledged on this branch. Only an admin can verify those.
			while (vibe.liteming.gensokyodanmaku.content.spell.certification.PendingRewardStorage.claimNext(player, false)
					== vibe.liteming.gensokyodanmaku.content.spell.certification.PendingRewardStorage.Result.DELIVERED) {
			}
		}
	}

	@SubscribeEvent
	public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
		clearPlayerSpells(event.getEntity());
	}

	@SubscribeEvent
	public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
		if (event.getEntity() instanceof ServerPlayer sp) {
			var trial = vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationManager.INSTANCE.getActiveTrial(sp);
			if (trial != null) trial.onDisconnect();
		}
		clearPlayerSpells(event.getEntity());
	}

	@SubscribeEvent
	public static void onPlayerClone(PlayerEvent.Clone event) {
		if (event.isWasDeath()) {
			// Runtime references are not copied into the new attachment. Stop the
			// original player's casts before resetting the copied combat metadata.
			clearPlayerSpells(event.getOriginal());
			clearPlayerSpells(event.getEntity());
		}
	}

	private static void clearPlayerSpells(LivingEntity entity) {
		if (entity instanceof ServerPlayer player) {
			ClassicControlService.reset(player);
			GrazeCapability.HOLDER.get(player).clearCombatState(true);
			SpellContainer.clear(player);
		}
	}
}
