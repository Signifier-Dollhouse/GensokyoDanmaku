package vibe.liteming.gensokyodanmaku.content.spell.mover;

import dev.xkmc.danmakuapi.content.spell.mover.MoverInfo;
import dev.xkmc.danmakuapi.content.spell.mover.TargetPosMover;
import dev.xkmc.fastprojectileapi.entity.ProjectileMovement;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;
import net.minecraft.world.phys.Vec3;

/** Follow the live owner without rotating the independent aim. */
@SerialClass
public final class OwnerOrbitMover extends TargetPosMover {
	@SerialField private double radius, speed, phase, height;

	public OwnerOrbitMover() {}

	public OwnerOrbitMover(double radius, double speed, double phase, double height) {
		this.radius = radius;
		this.speed = speed;
		this.phase = phase;
		this.height = height;
	}

	public Vec3 at(Vec3 center, int tick) {
		double angle = phase + speed * tick;
		return center.add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
	}

	@Override
	public Vec3 pos(MoverInfo info) {
		var traceable = info.self() == null ? null : info.self().asTraceable();
		Vec3 center = MoverOwner.ownerPosition(traceable == null ? null : traceable.getOwner());
		return center == null ? info.prevPos() : at(center, info.tick());
	}

	@Override
	public ProjectileMovement move(MoverInfo info) {
		var projectile = info.self() == null ? null : info.self().self();
		Vec3 rotation = projectile == null ? MoverOwner.rotation(info) : projectile.rot();
		return new ProjectileMovement(pos(info).subtract(info.prevPos()), rotation);
	}
}
