package vibe.liteming.gensokyodanmaku.compat.kubejs;

import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuDeathMode;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuDeathModeHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.MobSpellManager;

import java.util.Objects;

/** KubeJS-facing API for the lifetime of danmaku emitted by an entity. */
public final class YHDanmakuApi {

	private YHDanmakuApi() {
	}

	public static String getDeathMode(Entity entity) {
		return holder(entity).getDanmakuDeathMode().name();
	}

	public static void setDeathMode(Entity entity, String mode) {
		holder(entity).setDanmakuDeathMode(DanmakuDeathMode.parse(mode));
	}

	public static void setDeathMode(Entity entity, DanmakuDeathMode mode) {
		holder(entity).setDanmakuDeathMode(Objects.requireNonNull(mode, "mode"));
	}

	private static DanmakuDeathModeHolder holder(Entity entity) {
		Objects.requireNonNull(entity, "entity");
		if (entity instanceof DanmakuDeathModeHolder holder) return holder;
		if (entity instanceof LivingEntity living) {
			var driver = MobSpellManager.getDriver(living);
			if (driver != null) return driver;
		}
		throw new IllegalArgumentException("Entity does not support danmaku death mode: " + entity.getType());
	}
}
