package vibe.liteming.gensokyodanmaku.content.spell.mover;

import dev.xkmc.danmakuapi.content.spell.mover.MoverInfo;
import dev.xkmc.danmakuapi.content.spell.mover.TargetPosMover;
import dev.xkmc.fastprojectileapi.entity.ProjectileMovement;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import net.minecraft.world.phys.Vec3;

/** YH attached trajectory: follow the owner's center while preserving the shot's rotation. */
@SerialClass
public class AttachedMover extends TargetPosMover {

	@Override
	public Vec3 pos(MoverInfo info) {
		var self = info.self();
		if (self == null) return info.prevPos();
		var traceable = self.asTraceable();
		var owner = traceable == null ? null : traceable.getOwner();
		if (owner == null && self.self() != null) owner = self.self().getOwner();
		Vec3 position = MoverOwner.ownerPosition(owner);
		return position == null ? info.prevPos() : position;
	}

	@Override
	public ProjectileMovement move(MoverInfo info) {
		var projectile = info.self() == null ? null : info.self().self();
		Vec3 rotation = projectile == null ? MoverOwner.rotation(info) : projectile.rot();
		return new ProjectileMovement(pos(info).subtract(info.prevPos()), rotation);
	}
}
