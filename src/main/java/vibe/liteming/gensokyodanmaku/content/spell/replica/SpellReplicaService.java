package vibe.liteming.gensokyodanmaku.content.spell.replica;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;

public final class SpellReplicaService {

	private SpellReplicaService() {}

	public static SpellDefinition copyDefinition(SpellDefinition source, ResourceLocation copyId) {
		JsonObject root = SpellDefinition.CODEC.encodeStart(JsonOps.INSTANCE, source).result()
				.filter(JsonElement::isJsonObject).map(JsonElement::getAsJsonObject)
				.orElseThrow(() -> new IllegalArgumentException("source definition is not encodable"));
		root = root.deepCopy();
		JsonObject phases = root.getAsJsonObject("phases");
		if (phases == null || phases.size() == 0) throw new IllegalArgumentException("source has no phases");
		Map<String, String> phaseIds = new LinkedHashMap<>();
		for (String oldId : phases.keySet()) {
			ResourceLocation parsed = ResourceLocation.tryParse(oldId);
			if (parsed == null) throw new IllegalArgumentException("invalid phase id " + oldId);
			String suffix = parsed.getPath().startsWith(source.id.getPath() + "/")
					? parsed.getPath().substring(source.id.getPath().length())
					: "/phase/" + parsed.getPath();
			phaseIds.put(oldId, ResourceLocation.fromNamespaceAndPath(copyId.getNamespace(), copyId.getPath() + suffix).toString());
		}
		root.addProperty("id", copyId.toString());
		String entry = root.get("entry_phase").getAsString();
		root.addProperty("entry_phase", phaseIds.getOrDefault(entry, entry));
		JsonObject rewrittenPhases = new JsonObject();
		for (var phase : phases.entrySet()) {
			JsonObject value = phase.getValue().getAsJsonObject().deepCopy();
			String newPhaseId = phaseIds.get(phase.getKey());
			value.addProperty("id", newPhaseId);
			rewriteReferences(value, phaseIds, source.id.toString(), copyId.toString());
			rewrittenPhases.add(newPhaseId, value);
		}
		root.add("phases", rewrittenPhases);
		SpellDefinition copy = SpellDefinition.CODEC.parse(JsonOps.INSTANCE, root).result()
				.orElseThrow(() -> new IllegalArgumentException("rewritten definition is not decodable"));
		copy.itemForm = copy.itemForm.withCardType(SpellCardType.NORMAL).withExSpell(false);
		return copy;
	}

	private static void rewriteReferences(JsonElement element, Map<String, String> phaseIds,
			String oldSpellId, String newSpellId) {
		if (element.isJsonArray()) {
			for (JsonElement child : element.getAsJsonArray()) rewriteReferences(child, phaseIds, oldSpellId, newSpellId);
			return;
		}
		if (!element.isJsonObject()) return;
		JsonObject object = element.getAsJsonObject();
		for (var entry : object.entrySet()) {
			JsonElement value = entry.getValue();
			if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
				String current = value.getAsString();
				if (("target_phase".equals(entry.getKey()) || "phase_id".equals(entry.getKey()))
						&& phaseIds.containsKey(current)) {
					object.addProperty(entry.getKey(), phaseIds.get(current));
				} else if ("spell_id".equals(entry.getKey()) && oldSpellId.equals(current)) {
					object.addProperty(entry.getKey(), newSpellId);
				}
			} else {
				rewriteReferences(value, phaseIds, oldSpellId, newSpellId);
			}
		}
	}
}
