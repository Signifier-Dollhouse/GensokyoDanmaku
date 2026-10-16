package dev.xkmc.gensokyodanmaku.init.registrate;

import com.tterrag.registrate.util.entry.ItemEntry;
import dev.xkmc.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import dev.xkmc.gensokyodanmaku.init.GensokyoDanmaku;

public class GDMItems {

	public static final ItemEntry<DynamicSpellItem> DYNAMIC_SPELL;

	static {
		DYNAMIC_SPELL = GensokyoDanmaku.REGISTRATE
				.item("dynamic_spell", DynamicSpellItem::new)
				.register();
	}

	public static void register() {
	}
}
