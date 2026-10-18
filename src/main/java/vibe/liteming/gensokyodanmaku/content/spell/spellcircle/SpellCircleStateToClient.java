package vibe.liteming.gensokyodanmaku.content.spell.spellcircle;

import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public record SpellCircleStateToClient(int entityId, String entityUuid, boolean hasOverride, boolean enabled,
		String circle, float size) implements SerialPacketBase<SpellCircleStateToClient> {

	public SpellCircleStateToClient(Entity entity) {
		this(entity.getId(), entity.getUUID().toString(),
				EntitySpellCircleManager.getServerOverride(entity) != null,
				EntitySpellCircleManager.getServerOverride(entity) != null && EntitySpellCircleManager.getServerOverride(entity).enabled(),
				EntitySpellCircleManager.getServerOverride(entity) != null && EntitySpellCircleManager.getServerOverride(entity).circle() != null
						? EntitySpellCircleManager.getServerOverride(entity).circle().toString() : "",
				EntitySpellCircleManager.getServerOverride(entity) != null ? EntitySpellCircleManager.getServerOverride(entity).size() : 1.0f);
	}

	@Override
	public void handle(Player player) {
		ResourceLocation loc = circle == null || circle.isEmpty() ? null : ResourceLocation.tryParse(circle);
		EntitySpellCircleManager.clientUpdate(entityId, entityUuid, hasOverride, enabled, loc, size);
	}
}
