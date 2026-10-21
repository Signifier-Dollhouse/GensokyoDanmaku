package vibe.liteming.gensokyodanmaku.init.registrate;

import com.tterrag.registrate.util.entry.ItemEntry;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellAuraItem;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellReplicaFilmItem;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;

public class GDMItems {

	public static final ItemEntry<DynamicSpellItem> DYNAMIC_SPELL;
	public static final ItemEntry<SpellAuraItem> NON_SPELL_AURA;
	public static final ItemEntry<SpellAuraItem> TIMEOUT_SPELL_AURA;
	public static final ItemEntry<SpellAuraItem> LAST_SPELL_AURA;
	public static final ItemEntry<SpellAuraItem> EX_SPELL_AURA;
	public static final ItemEntry<SpellReplicaFilmItem> SPELL_REPLICA_FILM;

	static {
		DYNAMIC_SPELL = GensokyoDanmaku.REGISTRATE
				.item("dynamic_spell", DynamicSpellItem::new)
				.register();

		NON_SPELL_AURA = GensokyoDanmaku.REGISTRATE
				.item("non_spell_aura", p -> new SpellAuraItem(p, SpellCardType.NON_SPELL))
				.register();

		TIMEOUT_SPELL_AURA = GensokyoDanmaku.REGISTRATE
				.item("timeout_spell_aura", p -> new SpellAuraItem(p, SpellCardType.TIMEOUT_SPELL))
				.register();

		LAST_SPELL_AURA = GensokyoDanmaku.REGISTRATE
				.item("last_spell_aura", p -> new SpellAuraItem(p, SpellCardType.LAST_SPELL))
				.register();

		EX_SPELL_AURA = GensokyoDanmaku.REGISTRATE
				.item("ex_spell_aura", p -> new SpellAuraItem(p, SpellCardType.NORMAL, true))
				.register();

		SPELL_REPLICA_FILM = GensokyoDanmaku.REGISTRATE
				.item("spell_replica_film", SpellReplicaFilmItem::new)
				.register();
	}

	public static void register() {
	}
}
