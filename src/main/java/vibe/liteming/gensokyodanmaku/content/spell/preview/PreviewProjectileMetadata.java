package vibe.liteming.gensokyodanmaku.content.spell.preview;

import net.minecraft.world.entity.Entity;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public final class PreviewProjectileMetadata {
	private static final Map<Entity, Integer> SOURCE_ACTION_INDEX = Collections.synchronizedMap(new WeakHashMap<>());

	private PreviewProjectileMetadata() {}

	public static void setSourceActionIndex(Entity entity, int index) {
		if (entity != null) {
			SOURCE_ACTION_INDEX.put(entity, index);
		}
	}

	public static int getSourceActionIndex(Entity entity) {
		return entity == null ? -1 : SOURCE_ACTION_INDEX.getOrDefault(entity, -1);
	}
}
