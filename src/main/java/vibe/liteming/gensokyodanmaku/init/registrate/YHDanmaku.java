package vibe.liteming.gensokyodanmaku.init.registrate;

import com.tterrag.registrate.util.entry.ItemEntry;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellAuraItem;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellReplicaFilmItem;

public class YHDanmaku {
	public static final ItemEntry<DynamicSpellItem> DYNAMIC_SPELL = GDMItems.DYNAMIC_SPELL;
	public static final ItemEntry<SpellAuraItem> NON_SPELL_AURA = GDMItems.NON_SPELL_AURA;
	public static final ItemEntry<SpellAuraItem> TIMEOUT_SPELL_AURA = GDMItems.TIMEOUT_SPELL_AURA;
	public static final ItemEntry<SpellAuraItem> LAST_SPELL_AURA = GDMItems.LAST_SPELL_AURA;
	public static final ItemEntry<SpellAuraItem> EX_SPELL_AURA = GDMItems.EX_SPELL_AURA;
	public static final ItemEntry<SpellReplicaFilmItem> SPELL_REPLICA_FILM = GDMItems.SPELL_REPLICA_FILM;
}
