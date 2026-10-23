package vibe.liteming.gensokyodanmaku.content.effect;

import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import vibe.liteming.gensokyodanmaku.content.client.beaten.BeatenVisualManager;

/** Phase and start time come from the server; clients never infer landing. */
public record BeatenStateToClient(int entityId, String entityUuid, String dimension,
        int phase, long startedAt) implements SerialPacketBase<BeatenStateToClient> {
    public BeatenStateToClient(Mob mob, int phase, long startedAt) {
        this(mob.getId(), mob.getStringUUID(), mob.level().dimension().location().toString(), phase, startedAt);
    }

    @Override public void handle(Player player) {
        if (!player.level().dimension().location().toString().equals(dimension)) return;
        if (!(player.level().getEntity(entityId) instanceof Mob mob) || !mob.getStringUUID().equals(entityUuid)) return;
        int previous = BeatenMobState.phase(mob);
        BeatenMobState.receive(mob, phase, startedAt);
        if (previous != phase) BeatenVisualManager.phaseChanged(mob, previous, phase, startedAt);
    }
}
