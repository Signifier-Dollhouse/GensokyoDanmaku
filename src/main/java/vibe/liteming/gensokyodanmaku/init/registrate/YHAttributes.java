package vibe.liteming.gensokyodanmaku.init.registrate;

import dev.xkmc.l2core.init.reg.registrate.SimpleEntry;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import dev.xkmc.l2core.init.reg.registrate.L2Registrate;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

public class YHAttributes {

	public static final double MAX_POWER_BONUS_LIMIT = 10;

	public static final SimpleEntry<Attribute> MAX_RESOURCE, MAX_POWER, INITIAL_RESOURCE, INITIAL_POWER, GRAZE_EFFECTIVENESS, HITBOX;

	static {
		var reg = GensokyoDanmaku.REGISTRATE;
		MAX_RESOURCE = reg(reg, "max_resource", 0, -10, 10, "Additional Max Resource");
		MAX_POWER = reg(reg, "max_power", 0, -10, MAX_POWER_BONUS_LIMIT, "Additional Max Power");
		INITIAL_RESOURCE = reg(reg, "initial_resource", 0, -10, 10, "Additional Initial Resource");
		INITIAL_POWER = reg(reg, "initial_power", 0, -10, 10, "Additional Initial Power");
		GRAZE_EFFECTIVENESS = reg(reg, "graze_effectiveness", 1, 0, 10, "Graze Multiplier");
		HITBOX = reg(reg, "hit_box", 1, 0, 10, "Danmaku Hit Box Scale");
	}

	public static SimpleEntry<Attribute> reg(L2Registrate reg, String id, double def, double min, double max, String name) {
		reg.addRawLang("attribute." + reg.getModid() + "." + id, name);
		return new SimpleEntry<>(reg.generic(id, Registries.ATTRIBUTE, () ->
				new RangedAttribute("attribute." + reg.getModid() + "." + id, def, min, max)
						.setSyncable(true)).register());
	}

	public static void register() {
	}
}
