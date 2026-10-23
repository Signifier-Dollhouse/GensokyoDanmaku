package vibe.liteming.gensokyodanmaku.content.effect;

import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.spell.item.SpellContainer;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.registrate.YHEffects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Set;

/** Server-owned defeat restrictions with client pose projection and reversible AI state. */
@EventBusSubscriber(modid = GensokyoDanmaku.MODID)
public final class BeatenEffect extends MobEffect {

	public static final int PLAYER_WALK_GRACE_TICKS = 600;
	private static final String ACTIVE = "gensokyo_danmaku:beaten_active";
	private static final String NO_AI = "gensokyo_danmaku:beaten_previous_no_ai";
	private static final String NO_GRAVITY = "gensokyo_danmaku:beaten_previous_no_gravity";
	private static final Set<ResourceLocation> NO_BEATEN_FAIRIES = Set.of(
			ResourceLocation.fromNamespaceAndPath("gensokyolegacy", "plain_fairy"),
			ResourceLocation.fromNamespaceAndPath("touhou_little_maid", "fairy"));

	public BeatenEffect() {
		super(MobEffectCategory.HARMFUL, 0x555555);
		addAttributeModifier(Attributes.MAX_HEALTH,
				ResourceLocation.fromNamespaceAndPath(GensokyoDanmaku.MODID, "beaten"),
				-0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
	}

	public static boolean shouldForcePlayerCrawl(Player player) {
		MobEffectInstance effect = player.getEffect(YHEffects.BEATEN.holder());
		return effect != null && (effect.isInfiniteDuration() || effect.getDuration() >= PLAYER_WALK_GRACE_TICKS);
	}

	/** Match legacy small-fairy defeat admission without depending on either optional mod. */
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public static void denyFairyBeaten(MobEffectEvent.Applicable event) {
		if (event.getEffectInstance().getEffect().equals(YHEffects.BEATEN.holder())
				&& NO_BEATEN_FAIRIES.contains(BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType()))) {
			event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
		}
	}

	@Override
	public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
		return true;
	}

	@Override
	public boolean applyEffectTick(LivingEntity entity, int amplifier) {
		applyRestrictions(entity);
		return true;
	}

	private static void applyRestrictions(LivingEntity entity) {
		entity.setSwimming(false);
		entity.setSprinting(false);
		var state = entity.getPersistentData();
		if (entity instanceof Player player) {
			state.putBoolean(ACTIVE, true);
			player.setForcedPose(shouldForcePlayerCrawl(player) ? Pose.SWIMMING : null);
			if (player instanceof ServerPlayer serverPlayer) {
				SpellContainer.clearForBeaten(serverPlayer);
				var effect = player.getEffect(YHEffects.BEATEN.holder());
				GrazeCapability.HOLDER.get(player).setWeak(effect == null ? 0
						: effect.isInfiniteDuration() ? Integer.MAX_VALUE : effect.getDuration());
				if (player.getAbilities().flying) {
					player.getAbilities().flying = false;
					player.onUpdateAbilities();
				}
				player.setHealth(Math.min(player.getHealth(), player.getMaxHealth() / 2));
			}
		} else if (entity instanceof Mob mob && !entity.level().isClientSide()) {
			if (!state.getBoolean(ACTIVE)) {
				state.putBoolean(NO_AI, mob.isNoAi());
				state.putBoolean(NO_GRAVITY, mob.isNoGravity());
			}
			state.putBoolean(ACTIVE, true);
			BeatenMobState.begin(mob);
			mob.getNavigation().stop();
			mob.setAggressive(false);
			mob.setTarget(null);
			mob.setNoAi(true);
			mob.setNoGravity(false);
			mob.setPose(Pose.STANDING);
			// Keep gravity and vertical velocity: defeat must not suspend a mob in midair.
			mob.setDeltaMovement(0, mob.getDeltaMovement().y, 0);
		}
	}

	private static void update(LivingEntity entity) {
		if (entity.hasEffect(YHEffects.BEATEN.holder())) {
			// Effects tick on the server; tracked players also need the same client pose.
			if (entity.level().isClientSide()) applyRestrictions(entity);
			else if (entity instanceof Mob mob) {
				applyRestrictions(mob);
				BeatenMobState.tick(mob);
			}
			return;
		}
		var state = entity.getPersistentData();
		if (!state.getBoolean(ACTIVE)) return;
		state.remove(ACTIVE);
		entity.setSwimming(false);
		if (entity instanceof Player player) {
			player.setForcedPose(null);
			if (!player.level().isClientSide()) GrazeCapability.HOLDER.get(player).setWeak(0);
		} else if (entity instanceof Mob mob && !entity.level().isClientSide()) {
			BeatenMobState.clear(mob);
			mob.setNoAi(state.getBoolean(NO_AI));
			mob.setNoGravity(state.getBoolean(NO_GRAVITY));
			state.remove(NO_AI);
			state.remove(NO_GRAVITY);
		}
	}

	@SubscribeEvent
	public static void tickPlayer(PlayerTickEvent.Post event) {
		update(event.getEntity());
	}

	@SubscribeEvent
	public static void tickEntity(EntityTickEvent.Post event) {
		if (event.getEntity() instanceof LivingEntity living && !(living instanceof Player)) update(living);
	}

	@Override
	public void onEffectStarted(LivingEntity entity, int amplifier) {
		// Called after the effect is installed, so duration/pose read the new instance.
		applyRestrictions(entity);
	}

	@Override
	public void fillEffectCures(java.util.Set<net.neoforged.neoforge.common.EffectCure> cures,
			MobEffectInstance effect) {
		// Recovery uses elapsed time/healing, matching the original uncureable effect.
	}

	@SubscribeEvent
	public static void heal(LivingHealEvent event) {
		if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()) return;
		MobEffectInstance effect = player.getEffect(YHEffects.BEATEN.holder());
		if (effect == null) return;
		if (!effect.isInfiniteDuration()) {
			int remaining = Math.max(0, effect.getDuration() - (int) (event.getAmount() * 20));
			player.removeEffect(YHEffects.BEATEN.holder());
			if (remaining > 0) player.addEffect(new MobEffectInstance(YHEffects.BEATEN.holder(), remaining,
					effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon()));
		}
		if (player.hasEffect(YHEffects.BEATEN.holder()) && player.getHealth() >= player.getMaxHealth() / 2) event.setAmount(0);
		update(player);
	}
}
