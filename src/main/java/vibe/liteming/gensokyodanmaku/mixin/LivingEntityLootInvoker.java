package vibe.liteming.gensokyodanmaku.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Retain YH's defeat loot without killing an arbitrary spell host. */
@Mixin(LivingEntity.class)
public interface LivingEntityLootInvoker {

	@Invoker("dropAllDeathLoot")
	void gensokyoDanmaku$dropAllDeathLoot(ServerLevel level, DamageSource source);
}
