package vibe.liteming.gensokyodanmaku.content.spell.mover;

import dev.xkmc.danmakuapi.content.spell.mover.MoverInfo;
import dev.xkmc.danmakuapi.content.spell.mover.TargetPosMover;
import dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder;
import dev.xkmc.fastprojectileapi.entity.ProjectileMovement;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

@SerialClass
public class AttachedFreeRotMover extends TargetPosMover {

	private LivingEntity getOwner(MoverInfo info) {
		var e = info.self();
		if (e.asTraceable() != null && e.asTraceable().getOwner() instanceof LivingEntity le) {
			return le;
		}
		if (e.self() != null && e.self().getOwner() instanceof LivingEntity le) {
			return le;
		}
		return null;
	}

	@Override
	public Vec3 pos(MoverInfo info) {
		LivingEntity owner = getOwner(info);
		if (owner instanceof CardHolder holder) {
			return holder.center();
		} else if (owner != null) {
			return owner.position().add(0, owner.getBbHeight() / 2, 0);
		}
		return info.prevPos();
	}

	@Override
	public ProjectileMovement move(MoverInfo info) {
		Vec3 rot = info.self().self().rot();
		LivingEntity owner = getOwner(info);
		Vec3 ownerForward = owner instanceof CardHolder holder ? holder.forward() : (owner != null ? owner.getForward() : null);
		if (ownerForward != null && ownerForward.lengthSqr() > 1e-8) {
			rot = ProjectileMovement.of(ownerForward).rot();
		}
		return new ProjectileMovement(pos(info).subtract(info.prevPos()), rot);
	}

}
