package vibe.liteming.gensokyodanmaku.compat.ysm;

import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** Same server-timed snapshot for a player or an entity casting an attached spell. */
public record YsmSpellHintToClient(int entityId, String entityUuid, String dimension,
        String hint, long expiresAt, long sequence) implements SerialPacketBase<YsmSpellHintToClient> {
    public YsmSpellHintToClient(LivingEntity entity, YsmSpellHintState state) {
        this(entity.getId(), entity.getStringUUID(), entity.level().dimension().location().toString(),
                state.hint(), state.expiresAt(), state.sequence());
    }
    @Override public void handle(Player player) { YsmSpellHintClient.receive(this); }
}
