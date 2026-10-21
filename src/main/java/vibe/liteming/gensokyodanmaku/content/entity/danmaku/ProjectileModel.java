package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;
import vibe.liteming.gensokyodanmaku.content.spell.definition.YsmProjectileConfig;

/** Resolved presentation snapshot; never controls projectile physics. */
@SerialClass
public final class ProjectileModel {
	@SerialField public String model = "";
	@SerialField public float scale = 1;
	@SerialField public int maxInstances;
	@SerialField public float forward, right, up, pitch, yaw, tilt;

	public void configure(YsmProjectileConfig config) {
		model = config.enabled() ? config.model() : "";
		scale = config.modelScale();
		maxInstances = config.maxInstances();
		forward = config.offsetForward(); right = config.offsetRight(); up = config.offsetUp();
		pitch = config.pitchOffset(); yaw = config.yawOffset(); tilt = config.tiltOffset();
	}
	public boolean enabled() { return !model.isBlank() && maxInstances > 0; }
}
