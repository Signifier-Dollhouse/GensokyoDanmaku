package vibe.liteming.gensokyodanmaku.content.spell.mover;
import dev.xkmc.danmakuapi.content.spell.mover.DanmakuMover;
import dev.xkmc.danmakuapi.content.spell.mover.MoverInfo;

import dev.xkmc.fastprojectileapi.entity.ProjectileMovement;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;
import net.minecraft.world.phys.Vec3;

@SerialClass
public class FixedDirMover extends DanmakuMover {

	@SerialField
	private DanmakuMover mover;
	@SerialField
	private Vec3 dir;

	public FixedDirMover() {
	}

	public FixedDirMover(DanmakuMover mover, Vec3 dir) {
		this.mover = mover;
		this.dir = dir;
	}

	

	@Override
	public ProjectileMovement move(MoverInfo info) {
		return new ProjectileMovement(mover.move(info).vec(),
				ProjectileMovement.of(dir).rot());
	}

}
