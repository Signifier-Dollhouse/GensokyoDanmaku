package vibe.liteming.gensokyodanmaku.content.spell.runtime;

import vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior;
import vibe.liteming.gensokyodanmaku.content.spell.action.DataDrivenTrailAction;
import vibe.liteming.gensokyodanmaku.content.spell.definition.DanmakuColor;
import vibe.liteming.gensokyodanmaku.content.spell.definition.DanmakuDamageType;
import vibe.liteming.gensokyodanmaku.content.spell.definition.NumberProvider;
import vibe.liteming.gensokyodanmaku.content.spell.definition.YsmProjectileConfig;
import net.minecraft.world.entity.Entity;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public class DanmakuEntityHelper {

	public static class ProjectileData {
		public float visualScale = 1.0f;
		public NumberProvider visualScaleFunction;
		public DanmakuColor color;
		public double callbackLifetime = -1;
		public double callbackSpread;
		public DanmakuDamageType damageTypeOverride;
		public DataDrivenTrailAction onTrail;
		public boolean previewFlight;

		public boolean trailDue(boolean client, int age) {
			return (!client || previewFlight) && age > 0 && age % Math.max(1, trailInterval) == 0;
		}

		public int trailInterval = 1;
		public DataDrivenTrailAction onHitEntity;
		public DataDrivenTrailAction onHitBlock;
		public DataDrivenTrailAction onExpiry;
		public HitBehavior hitBehaviorEntity = HitBehavior.CONTINUE;
		public HitBehavior hitBehaviorBlock = HitBehavior.CONTINUE;
	}

	private static final Map<Entity, ProjectileData> DATA = Collections.synchronizedMap(new WeakHashMap<>());

	public static ProjectileData getOrCreate(Entity entity) {
		return DATA.computeIfAbsent(entity, e -> new ProjectileData());
	}

	public static ProjectileData get(Entity entity) {
		return DATA.get(entity);
	}
}
