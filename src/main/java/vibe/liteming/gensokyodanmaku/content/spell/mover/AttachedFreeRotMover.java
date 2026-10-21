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
		if (e == null) return null;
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
		Vec3 position = MoverOwner.ownerPosition(owner);
		return position == null ? info.prevPos() : position;
	}

	@Override
	public ProjectileMovement move(MoverInfo info) {
		var entity = MoverOwner.entity(info);
		Vec3 rot = entity == null ? Vec3.ZERO : new Vec3(
				Math.toRadians(entity.getXRot()), Math.toRadians(entity.getYRot()), 0);
		LivingEntity owner = getOwner(info);
		Vec3 ownerForward = owner instanceof CardHolder holder ? holder.forward() : (owner != null ? owner.getForward() : null);
		if (ownerForward != null && ownerForward.lengthSqr() > 1e-8) {
			rot = ProjectileMovement.of(ownerForward).rot();
		}
		return new ProjectileMovement(pos(info).subtract(info.prevPos()), rot);
	}

}
