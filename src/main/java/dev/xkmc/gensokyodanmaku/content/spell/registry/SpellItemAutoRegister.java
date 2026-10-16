package dev.xkmc.gensokyodanmaku.content.spell.registry;

import dev.xkmc.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import dev.xkmc.gensokyodanmaku.content.spell.definition.SpellDefinition;
import dev.xkmc.gensokyodanmaku.content.spell.runtime.SpellRegistry;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

/**
 * Populates creative tabs with DynamicSpellItem stacks for all SpellDefinitions
 * that have itemForm.generate() == true.
 */
public class SpellItemAutoRegister {

	/**
	 * Call during creative tab build event to add dynamic spell item stacks.
	 */
	public static void populateCreativeTab(CreativeModeTab.Output output) {
		for (var entry : SpellRegistry.getAll().entrySet()) {
			SpellDefinition def = entry.getValue();
			if (def.itemForm.generate()) {
				ItemStack stack = DynamicSpellItem.createStack(
						dev.xkmc.gensokyodanmaku.init.registrate.GDMItems.DYNAMIC_SPELL.get(), entry.getKey());
				output.accept(stack);
			}
		}
	}
}
