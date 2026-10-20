package vibe.liteming.gensokyodanmaku.content.spell.game;

import net.minecraft.world.item.DyeColor;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry;

import java.util.ArrayList;
import java.util.List;

/**
 * Registers the spell cards that shipped with the pre-migration YH runtime.
 *
 * <p>The definitions are kept in {@link MigratedSpellCards}; this class is
 * deliberately only the startup wiring.  Keeping the two concerns separate
 * makes it possible to use the definitions from the editor/self-check without
 * accidentally changing the live registry.</p>
 */
public final class BuiltinSpellCards {

	private static final Object LOCK = new Object();
	private static boolean registered;

	private BuiltinSpellCards() {
	}

	/**
	 * Installs all code-owned definitions into the runtime registry.
	 * Registration is idempotent because common setup may be invoked again by a
	 * dev environment or by a test harness.
	 */
	public static void registerDefaults() {
		synchronized (LOCK) {
			if (registered) return;

			List<SpellDefinition> definitions = new ArrayList<>();

			// Touhou Little Maid character cards migrated from the old Java cards.
			definitions.add(MigratedSpellCards.sunnyMilk());
			definitions.add(MigratedSpellCards.lunaChild());
			definitions.add(MigratedSpellCards.starSapphire());
			definitions.add(MigratedSpellCards.cirno());
			definitions.add(MigratedSpellCards.mystia());
			definitions.add(MigratedSpellCards.youmu());
			definitions.add(MigratedSpellCards.larva());
			definitions.add(MigratedSpellCards.sanae());
			definitions.add(MigratedSpellCards.clown());
			definitions.add(MigratedSpellCards.sakuya());
			definitions.add(MigratedSpellCards.kisin());
			definitions.add(MigratedSpellCards.remilia());
			definitions.add(MigratedSpellCards.doremi());
			definitions.add(MigratedSpellCards.koishi());
			definitions.add(MigratedSpellCards.reimu());
			definitions.add(MigratedSpellCards.yukari());
			definitions.add(MigratedSpellCards.marisa());

			// Rumia's entity-owned cards are also code-defined built-ins.
			definitions.add(MigratedSpellCards.rumia());
			definitions.add(MigratedSpellCards.exRumia());

			registerFairyCards(definitions);
			for (SpellDefinition definition : definitions) {
				SpellRegistry.registerDefault(definition);
			}
			registered = true;
		}
	}

	private static void registerFairyCards(List<SpellDefinition> definitions) {
		// YH used the generic card for small-fairy IDs. The two stronger fairy
		// types have dedicated cards; the 0..15 values intentionally resolve to
		// this generic definition at runtime.
		definitions.add(MigratedSpellCards.genericFairy());
		// Light-purple and gold are the two medium-fairy variants from YH.
		definitions.add(MigratedSpellCards.mediumFairy(16, DyeColor.MAGENTA, DyeColor.PURPLE));
		definitions.add(MigratedSpellCards.mediumFairy(17, DyeColor.ORANGE, DyeColor.YELLOW));
	}
}
