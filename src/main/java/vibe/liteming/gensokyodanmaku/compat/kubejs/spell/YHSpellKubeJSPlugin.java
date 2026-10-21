package vibe.liteming.gensokyodanmaku.compat.kubejs.spell;

import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.ClassFilter;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptManager;
import dev.latvian.mods.kubejs.script.ScriptType;
import vibe.liteming.gensokyodanmaku.content.spell.action.SpellActions;
import vibe.liteming.gensokyodanmaku.content.spell.condition.SpellConditions;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntimeAccess;

/** The original spell scripting surface, adapted to KubeJS 2101. */
public final class YHSpellKubeJSPlugin implements KubeJSPlugin {
	@Override public void registerEvents(EventGroupRegistry registry) {
		registry.register(YHSpellKubeJSEvents.GROUP);
	}
	@Override public void registerBindings(BindingRegistry registry) {
		registry.add("SpellRegistry", SpellRegistry.class);
		registry.add("YHSpellRuntime", SpellRuntimeAccess.class);
		registry.add("YHSpellMarket", YHSpellMarket.class);
		registry.add("YHSpellConfig", YHSpellConfig.class);
		if (registry.type() == ScriptType.SERVER)
			registry.add("YHDanmaku", vibe.liteming.gensokyodanmaku.compat.kubejs.YHDanmakuApi.class);
		registry.add("SpellConditions", SpellConditions.class);
		registry.add("SpellActions", SpellActions.class);
	}
	@Override public void registerClasses(ClassFilter filter) {
		filter.allow("vibe.liteming.gensokyodanmaku.content.spell");
		filter.allow("vibe.liteming.gensokyodanmaku.compat.kubejs.spell");
		if (filter.scriptType == ScriptType.SERVER)
			filter.allow(vibe.liteming.gensokyodanmaku.compat.kubejs.YHDanmakuApi.class);
	}
	@Override public void init() {
		KubeJSSpellActions.register();
		KubeJSSpellConditions.register();
	}
	@Override public void afterScriptsLoaded(ScriptManager manager) {
		if (manager.scriptType == ScriptType.STARTUP) RegisterSpellsEventJS.fireAndRegister();
	}
}
