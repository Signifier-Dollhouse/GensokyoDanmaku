package vibe.liteming.gensokyodanmaku.content.spell.registry;

import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

import java.util.HashSet;
import java.util.Set;

/**
 * Populates creative tabs with DynamicSpellItem stacks for all SpellDefinitions
 * that have itemForm.generate() == true.
 */
public class SpellItemAutoRegister {

	/**
	 * Call during creative tab build event to add dynamic spell item stacks.
	 */
	public static void populateCreativeTab(CreativeModeTab.Output output) {
		Set<String> addedSpellIds = new HashSet<>();
		for (var entry : SpellRegistry.getAll().entrySet()) {
			SpellDefinition def = entry.getValue();
			if (def != null && def.itemForm != null && def.itemForm.generate()
					&& addedSpellIds.add(entry.getKey().toString())) {
				ItemStack stack = DynamicSpellItem.createStack(
						vibe.liteming.gensokyodanmaku.init.registrate.GDMItems.DYNAMIC_SPELL.get(), entry.getKey());
				acceptIfMissing(output, stack);
			}
		}
	}

	/** Avoids NeoForge's duplicate-entry exception using ItemStack component equality. */
	public static void acceptIfMissing(CreativeModeTab.Output output, ItemStack stack) {
		if (!(output instanceof BuildCreativeModeTabContentsEvent event)) {
			output.accept(stack);
			return;
		}

		// The search tab is assembled from parent tabs. Writing both backing sets
		// here races Registrate's search callback and is unnecessary.
		if (!containsSameStack(event.getParentEntries(), stack)) {
			acceptSafely(output, stack, CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
		}
	}

	/** Adds a base item only to this tab, leaving Registrate's search entry alone. */
	public static void acceptParentIfMissing(BuildCreativeModeTabContentsEvent event, ItemStack stack) {
		if (!containsSameStack(event.getParentEntries(), stack)) {
			acceptSafely(event, stack, CreativeModeTab.TabVisibility.PARENT_TAB_ONLY);
		}
	}

	private static boolean containsSameStack(Iterable<ItemStack> entries, ItemStack wanted) {
		for (ItemStack existing : entries) {
			if (ItemStack.isSameItemSameComponents(existing, wanted)) return true;
		}
		return false;
	}

	private static void acceptSafely(CreativeModeTab.Output output, ItemStack stack,
			CreativeModeTab.TabVisibility visibility) {
		try {
			output.accept(stack, visibility);
		} catch (IllegalArgumentException duplicate) {
			// NeoForge's backing set is strict. A second mod-bus callback can race
			// the query above; a duplicate is already represented, so keep inventory
			// construction alive while preserving other argument errors.
			String message = duplicate.getMessage();
			if (message == null || !message.contains("already exists")) throw duplicate;
		}
	}
}
