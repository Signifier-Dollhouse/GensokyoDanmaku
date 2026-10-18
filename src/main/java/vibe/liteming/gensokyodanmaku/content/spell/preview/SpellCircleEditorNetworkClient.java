package vibe.liteming.gensokyodanmaku.content.spell.preview;

import vibe.liteming.gensokyodanmaku.content.spell.spellcircle.SpellCircleEditorSyncToServer;
import vibe.liteming.gensokyodanmaku.content.spell.spellcircle.SpellComponent;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

public class SpellCircleEditorNetworkClient {

	public static void save(ResourceLocation id, SpellComponent component) {
		GensokyoDanmaku.HANDLER.toServer(new SpellCircleEditorSyncToServer(id, component));
	}

	public static void save(ResourceLocation id, Map<ResourceLocation, SpellComponent> components) {
		GensokyoDanmaku.HANDLER.toServer(SpellCircleEditorSyncToServer.batch(id, components));
	}

	public static void delete(ResourceLocation id) {
		GensokyoDanmaku.HANDLER.toServer(SpellCircleEditorSyncToServer.delete(id));
	}

}
