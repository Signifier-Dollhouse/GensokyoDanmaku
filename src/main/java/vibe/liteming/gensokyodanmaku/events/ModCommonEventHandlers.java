package vibe.liteming.gensokyodanmaku.events;

import vibe.liteming.gensokyodanmaku.content.spell.registry.SpellItemAutoRegister;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.registrate.GDMItems;
import vibe.liteming.gensokyodanmaku.init.registrate.YHAttributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;

import java.util.List;

@EventBusSubscriber(modid = GensokyoDanmaku.MODID, bus = EventBusSubscriber.Bus.MOD)
public class ModCommonEventHandlers {

	@SubscribeEvent
	public static void modifyAttributes(EntityAttributeModificationEvent event) {
		event.add(EntityType.PLAYER, YHAttributes.INITIAL_POWER.holder());
		event.add(EntityType.PLAYER, YHAttributes.INITIAL_RESOURCE.holder());
		event.add(EntityType.PLAYER, YHAttributes.MAX_POWER.holder());
		event.add(EntityType.PLAYER, YHAttributes.MAX_RESOURCE.holder());
		event.add(EntityType.PLAYER, YHAttributes.GRAZE_EFFECTIVENESS.holder());
		for (var type : event.getTypes()) {
			if (!event.has(type, YHAttributes.HITBOX.holder())) {
				event.add(type, YHAttributes.HITBOX.holder());
			}
		}
	}

	@SubscribeEvent
	public static void onBuildCreativeTabs(BuildCreativeModeTabContentsEvent event) {
		// Dynamic cards are generated entries rather than registered item variants.
		// Keep one injection point; rebuilding both vanilla tabs makes the same
		// component-bearing stack vulnerable to NeoForge's strict duplicate check.
		if (CreativeModeTabs.COMBAT.equals(event.getTabKey())) {
			// JEI enumerates category tabs, not the SEARCH tab used by Registrate's
			// default item registration. Include the unbound card and its materials.
			for (var material : List.of(GDMItems.DYNAMIC_SPELL, GDMItems.SPELL_REPLICA_FILM,
					GDMItems.NON_SPELL_AURA, GDMItems.TIMEOUT_SPELL_AURA,
					GDMItems.LAST_SPELL_AURA, GDMItems.EX_SPELL_AURA)) {
				SpellItemAutoRegister.acceptParentIfMissing(event, material.asStack());
			}
			for (var card : GDMItems.PRESET_SPELLS) {
				SpellItemAutoRegister.acceptParentIfMissing(event, card.asStack());
			}
			SpellItemAutoRegister.populateCreativeTab(event);
		}
	}
}
