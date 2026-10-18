package vibe.liteming.gensokyodanmaku.content.spell.spellcircle;

import dev.xkmc.l2core.serial.config.BaseConfig;
import dev.xkmc.l2core.serial.config.CollectType;
import dev.xkmc.l2core.serial.config.ConfigCollect;

import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

@SerialClass
public class SpellCircleConfig extends BaseConfig {

	private static Set<ResourceLocation> cachedBuiltinIds = null;

	/**
	 * Returns the IDs supplied by resource-pack config entries.  The merged map is
	 * also used for server/world overrides, so looking at it cannot tell a built-in
	 * circle from one loaded from {@link CustomSpellCircleStorage}.  The individual
	 * entries exposed by {@link vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku#SPELL} are the immutable source
	 * definitions and therefore provide the same distinction as SpellRegistry's
	 * built-in snapshot.
	 */
	public static Set<ResourceLocation> builtinIds() {
		if (cachedBuiltinIds != null) {
			return cachedBuiltinIds;
		}
		Set<ResourceLocation> ids = new HashSet<>();
		for (SpellCircleConfig config : vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.SPELL.getAll()) {
			if (config == null || config.map == null) {
				continue;
			}
			for (String key : config.map.keySet()) {
				ResourceLocation id = ResourceLocation.tryParse(key);
				if (id != null) {
					ids.add(id);
					if (id.getNamespace().equals("youkaishomecoming")) {
						ids.add(ResourceLocation.fromNamespaceAndPath(
								vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.MODID, id.getPath()));
					}
				}
			}
		}
		cachedBuiltinIds = Set.copyOf(ids);
		return cachedBuiltinIds;
	}

	public static void invalidateBuiltinCache() {
		cachedBuiltinIds = null;
	}

	public static boolean isBuiltin(@Nullable ResourceLocation id) {
		return id != null && builtinIds().contains(id);
	}

	/** Return the packaged source component for a built-in ID, if available. */
	@Nullable
	public static SpellComponent builtinComponent(ResourceLocation id) {
		for (SpellCircleConfig config : vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.SPELL.getAll()) {
			if (config == null || config.map == null) {
				continue;
			}
			SpellComponent component = config.map.get(id.toString());
			if (component == null && id.getNamespace().equals(vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.MODID)) {
				component = config.map.get("youkaishomecoming:" + id.getPath());
			}
			if (component != null) {
				return component;
			}
		}
		return null;
	}

	@Nullable
	public static SpellComponent getFromConfig(ResourceLocation s) {
		if (s == null) return null;
		HashMap<String, SpellComponent> map = vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.SPELL.getMerged().map;
		SpellComponent direct = map.get(s.toString());
		if (direct != null) return direct;
		// Existing YH spell JSON uses the old namespace. Resolve it against the
		// standalone resource pack without rewriting player/world data in place.
		String path = s.getPath();
		if (s.getNamespace().equals(vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.MODID)) {
			return map.get("youkaishomecoming:" + path);
		}
		if (s.getNamespace().equals("youkaishomecoming")) {
			return map.get(vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.MODID + ":" + path);
		}
		return null;
	}

	@ConfigCollect(CollectType.MAP_OVERWRITE)
	@SerialField
	public HashMap<String, SpellComponent> map = new HashMap<>();

}
