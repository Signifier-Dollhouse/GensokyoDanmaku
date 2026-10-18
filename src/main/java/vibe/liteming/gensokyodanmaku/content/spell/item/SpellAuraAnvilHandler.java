package vibe.liteming.gensokyodanmaku.content.spell.item;

import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellAuraItem;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

/** Converts an unfinished dynamic card with a special-type aura in an anvil. */
@EventBusSubscriber(modid = GensokyoDanmaku.MODID)
public final class SpellAuraAnvilHandler {
	private SpellAuraAnvilHandler() {
	}

	@SubscribeEvent
	public static void onAnvilUpdate(AnvilUpdateEvent event) {
		ItemStack left = event.getLeft();
		ItemStack right = event.getRight();
		if (!(left.getItem() instanceof DynamicSpellItem)
				|| !(right.getItem() instanceof SpellAuraItem aura)) {
			return;
		}
		ItemStack output = createOutput(left, aura);
		if (output.isEmpty()) return;
		SpellCardType type = aura.type();
		event.setOutput(output);
		event.setMaterialCost(1);
		event.setCost(aura.isEx() ? 30 : switch (type) {
			case NON_SPELL -> 5;
			case TIMEOUT_SPELL -> 10;
			case LAST_SPELL -> 15;
			default -> 0;
		});
	}

	/** Build the conversion without mutating the input; shared by the event and recipes. */
	public static ItemStack createOutput(ItemStack left, SpellAuraItem aura) {
		if (!(left.getItem() instanceof DynamicSpellItem) || aura == null
				|| DynamicSpellItem.isComplete(left)
				|| CertifiedSpellValidator.isCertified(left)) return ItemStack.EMPTY;
		SpellCardType type = aura.type();
		if (!aura.isEx() && type != SpellCardType.NON_SPELL
				&& type != SpellCardType.TIMEOUT_SPELL
				&& type != SpellCardType.LAST_SPELL) {
			return ItemStack.EMPTY;
		}
		// A blank base may become a non-spell before it is named. Other special
		// card traits still apply only to an already bound unfinished definition.
		if (DynamicSpellItem.getSpellId(left) == null
				&& (aura.isEx() || type != SpellCardType.NON_SPELL)) return ItemStack.EMPTY;
		if (!aura.isEx() && type == SpellCardType.NON_SPELL
				&& DynamicSpellItem.isExSpell(left)) return ItemStack.EMPTY;
		ItemStack output = left.copy();
		if (aura.isEx()) {
			DynamicSpellItem.setExSpell(output, true);
		} else {
			DynamicSpellItem.setCardType(output, type);
			DynamicSpellItem.setExSpell(output, false);
		}
		return output;
	}
}
