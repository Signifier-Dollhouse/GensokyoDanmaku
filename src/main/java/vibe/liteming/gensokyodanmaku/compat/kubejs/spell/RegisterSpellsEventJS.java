package vibe.liteming.gensokyodanmaku.compat.kubejs.spell;

import dev.latvian.mods.kubejs.event.KubeEvent;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public class RegisterSpellsEventJS implements KubeEvent {

	private final List<SpellDefinitionBuilderJS> builders = new ArrayList<>();

	public SpellDefinitionBuilderJS create(String id) {
		var builder = new SpellDefinitionBuilderJS(ResourceLocation.parse(id));
		builders.add(builder);
		return builder;
	}

	static void fireAndRegister() {
		if (!YHSpellKubeJSEvents.REGISTER.hasListeners()) return;
		var event = new RegisterSpellsEventJS();
		YHSpellKubeJSEvents.REGISTER.post(event);
		for (var builder : event.builders) {
			SpellDefinition def = builder.build();
			SpellRegistry.registerDefault(def.id, def);
		}
	}
}
