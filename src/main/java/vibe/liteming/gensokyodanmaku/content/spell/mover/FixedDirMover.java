package vibe.liteming.gensokyodanmaku.content.spell.mover;
import dev.xkmc.danmakuapi.content.spell.mover.DanmakuMover;
import dev.xkmc.danmakuapi.content.spell.mover.MoverInfo;

import dev.xkmc.fastprojectileapi.entity.ProjectileMovement;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;
import dev.xkmc.danmakuapi.content.entity.DanmakuHelper;
import net.minecraft.world.phys.Vec3;

@SerialClass
public class FixedDirMover extends DanmakuMover implements CollisionRebasableMover {

	@SerialField
	private DanmakuMover mover;
	@SerialField
	private Vec3 dir;
	@SerialField
	private double degreesPerTick;

	public FixedDirMover() {
	}

	public FixedDirMover(DanmakuMover mover, Vec3 dir) {
		this(mover, dir, 0);
	}

	public FixedDirMover(DanmakuMover mover, Vec3 dir, double degreesPerTick) {
		this.degreesPerTick = degreesPerTick;
		this.mover = mover;
		this.dir = dir;
	}

	public static DanmakuMover pathOf(DanmakuMover mover) {
		return mover instanceof FixedDirMover facing ? facing.mover : mover;
	}

	public Vec3 facingAt(int tick) {
		return degreesPerTick == 0 ? dir : DanmakuHelper.getOrientation(dir).rotateDegrees(degreesPerTick * tick);
	}

	// Outer override wins. Within a group consult only its active children.
	static Vec3 overrideAt(DanmakuMover mover, int tick) {
		if (mover instanceof FixedDirMover fixed) return fixed.facingAt(tick);
		if (mover instanceof CompositeMover sequence) return sequence.overrideAt(tick);
		if (mover instanceof LayeredMover layers) return layers.overrideAt(tick);
		return null;
	}

	@Override
	public DanmakuMover rebaseAfterCollision(Vec3 position, Vec3 velocity, int tick) {
		if (!(mover instanceof CollisionRebasableMover path)) return null;
		return new FixedDirMover(path.rebaseAfterCollision(position, velocity, tick), dir, degreesPerTick);
	}

	@Override
	public ProjectileMovement move(MoverInfo info) {
		return new ProjectileMovement(mover.move(info).vec(), ProjectileMovement.of(facingAt(info.tick())).rot());
	}
}
