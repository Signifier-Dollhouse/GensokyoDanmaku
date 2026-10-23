package vibe.liteming.gensokyodanmaku.compat.ysm;

import dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import vibe.liteming.gensokyodanmaku.content.spell.spellcard.LivingCardHolder;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import vibe.liteming.gensokyodanmaku.init.registrate.YHEffects;
import vibe.liteming.gensokyodanmaku.content.effect.BeatenMobState;
import static vibe.liteming.gensokyodanmaku.compat.ysm.YsmPresentationSignals.Trigger;

/** Samples the spell host's authority without changing combat or physics. */
@EventBusSubscriber(modid = GensokyoDanmaku.MODID)
public final class YsmPresentationRuntime {
    private YsmPresentationRuntime() {}
    public static void tick(YsmRenderOverrideTarget target) {
        // Preview has its own explicit movement controls and presentation clock.
        if (!(target instanceof LivingEntity entity) || entity.level().isClientSide()) return;
        boolean beaten = entity.hasEffect(YHEffects.BEATEN.holder());
        Trigger state;
        if (beaten) state = switch (BeatenMobState.phase(entity)) {
            case BeatenMobState.DEFEAT -> Trigger.DEFEAT;
            case BeatenMobState.FALLING -> Trigger.FALLING;
            default -> Trigger.PRONE;
        };
        else if (entity.isPassenger() && entity.getVehicle() != null && entity.getVehicle().isAlive()
                && entity.getVehicle().shouldRiderSit()) state = Trigger.SIT;
        else if (entity.isSwimming()) state = Trigger.SWIM;
        else if (entity.isNoGravity()) state = Trigger.FLY;
        else if (!entity.onGround()) state = Trigger.AIRBORNE;
        else {
            double speed = YHModConfig.COMMON.modelPresentationWalkSpeed.get();
            double dx = entity.getX() - entity.xo, dz = entity.getZ() - entity.zo;
            state = Math.max(dx * dx + dz * dz, entity.getDeltaMovement().horizontalDistanceSqr()) > speed * speed
                    ? Trigger.WALK : Trigger.IDLE;
        }
        var current = target.getYsmSignals();
        boolean combat = current.combat() && !beaten && entity.isAlive();
        var opponent = entity instanceof LivingCardHolder holder ? holder.targetEntity() : null;
        var mode = combat && opponent != null && opponent.isAlive()
                ? opponent instanceof net.minecraft.world.entity.player.Player player
                    && vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability.HOLDER.get(player)
                        .isInSession(entity.getUUID()) ? YsmPresentationSignals.CombatMode.STG : YsmPresentationSignals.CombatMode.NORMAL
                : YsmPresentationSignals.CombatMode.NONE;
        long now = target.getYsmPresentationTime();
        var next = current.advance(state, combat, now).withCombatMode(mode, now);
        if (next != current) target.setYsmSignals(next);
    }
    public static void spellStarted(CardHolder holder) {
        YsmRenderOverrideTarget target = holder instanceof YsmRenderOverrideTarget value ? value
                : holder.self() instanceof YsmRenderOverrideTarget value ? value : null;
        if (target == null || !target.canMutateYsmPresentation()) return;
        var current = target.getYsmSignals();
        long now = target.getYsmPresentationTime();
        target.setYsmSignals(current.combat() ? current.fire(Trigger.SPELL_SWITCH, now)
                : current.advance(current.state(), true, now));
    }
    @SubscribeEvent public static void hurt(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0 || event.getEntity().level().isClientSide()
                || !(event.getEntity() instanceof YsmRenderOverrideTarget target)) return;
        target.setYsmSignals(target.getYsmSignals().hurt(target.getYsmPresentationTime()));
    }
}
