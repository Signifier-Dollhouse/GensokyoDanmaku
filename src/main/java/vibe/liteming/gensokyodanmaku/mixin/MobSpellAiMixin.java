package vibe.liteming.gensokyodanmaku.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.MobSpellManager;

/** Applies to goal-driven animals and Brain-driven custom mobs alike. */
@Mixin(Mob.class)
public abstract class MobSpellAiMixin {
    @Shadow @Final protected GoalSelector goalSelector;
    @Shadow @Final protected GoalSelector targetSelector;

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void gensokyoDanmaku$spellAi(CallbackInfo ci) {
        var driver = MobSpellManager.getDriver((Mob) (Object) this);
        if (driver == null) return;
        boolean wasControlling = driver.isControllingAi();
        if (!driver.tickControlledAi()) return;
        if (!wasControlling) {
            goalSelector.getAvailableGoals().stream().filter(WrappedGoal::isRunning).forEach(WrappedGoal::stop);
            targetSelector.getAvailableGoals().stream().filter(WrappedGoal::isRunning).forEach(WrappedGoal::stop);
        }
        ci.cancel();
    }
}
