package vibe.liteming.gensokyodanmaku.init.registrate;

import com.tterrag.registrate.util.entry.ItemEntry;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellAuraItem;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellReplicaFilmItem;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellItem;
import vibe.liteming.gensokyodanmaku.content.spell.player.*;
import dev.xkmc.danmakuapi.init.registrate.DanmakuItems;
import dev.xkmc.danmakuapi.content.spell.item.ItemSpell;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import java.util.List;
import java.util.function.Supplier;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;

public class GDMItems {

	public static final ItemEntry<DynamicSpellItem> DYNAMIC_SPELL;
	public static final ItemEntry<SpellAuraItem> NON_SPELL_AURA;
	public static final ItemEntry<SpellAuraItem> TIMEOUT_SPELL_AURA;
	public static final ItemEntry<SpellAuraItem> LAST_SPELL_AURA;
	public static final ItemEntry<SpellAuraItem> EX_SPELL_AURA;
	public static final ItemEntry<SpellReplicaFilmItem> SPELL_REPLICA_FILM;
	public static final List<ItemEntry<SpellItem>> PRESET_SPELLS;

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

		PRESET_SPELLS = List.of(
				preset("spell_reimu", ReimuItemSpell::new, true, () -> DanmakuItems.Bullet.CIRCLE.get(DyeColor.RED).get()),
				preset("spell_marisa", MarisaItemSpell::new, false, () -> DanmakuItems.Laser.LASER.get(DyeColor.WHITE).get()),
				preset("spell_sanae", SanaeItemSpell::new, false, () -> DanmakuItems.Bullet.SPARK.get(DyeColor.GREEN).get()),
				preset("spell_mystia", MystiaItemSpell::new, false, () -> DanmakuItems.Bullet.MENTOS.get(DyeColor.GREEN).get()),
				preset("spell_koishi", KoishiItemSpell::new, false, () -> DanmakuItems.Laser.LASER.get(DyeColor.BLUE).get()),
				preset("spell_remilia", RemiliaItemSpell::new, false, () -> DanmakuItems.Bullet.BUBBLE.get(DyeColor.RED).get()),
				preset("spell_yukari_laser", YukariItemSpellLaser::new, false, () -> DanmakuItems.Laser.LASER.get(DyeColor.RED).get()),
				preset("spell_yukari_butterfly", YukariItemSpellButterfly::new, false, () -> DanmakuItems.Bullet.BUTTERFLY.get(DyeColor.MAGENTA).get()),
				preset("spell_clownpiece", ClownItemSpell::new, true, () -> DanmakuItems.Laser.LASER.get(DyeColor.RED).get()));
	}

	private static ItemEntry<SpellItem> preset(String id, Supplier<? extends ItemSpell> spell,
			boolean requireTarget, Supplier<Item> projectile) {
		return GensokyoDanmaku.REGISTRATE.item(id, p -> new SpellItem(p, spell, requireTarget, projectile)).register();
	}

	public static void register() {
	}
}
