package vibe.liteming.gensokyodanmaku.content.spell.mover;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.phys.Vec3;

public interface MoverOwner {

	/** API projectiles expose self(); living shooters expose themselves as traceable. */
	static Entity entity(dev.xkmc.danmakuapi.content.spell.mover.MoverInfo info) {
		if (info == null || info.self() == null) return null;
		if (info.self().self() != null) return info.self().self();
		return info.self().asTraceable() instanceof Entity entity ? entity : null;
	}

	static Vec3 ownerPosition(Entity owner) {
		if (owner instanceof dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder holder) return holder.center();
		if (owner instanceof net.minecraft.world.entity.LivingEntity living)
			return living.position().add(0, living.getBbHeight() / 2, 0);
		return null;
	}

	static Vec3 rotation(dev.xkmc.danmakuapi.content.spell.mover.MoverInfo info) {
		Entity entity = entity(info);
		return entity == null ? Vec3.ZERO : new Vec3(
				Math.toRadians(entity.getXRot()), Math.toRadians(entity.getYRot()), 0);
	}

	Entity self();

	Vec3 rot();

	TraceableEntity asTraceable();

}
