package dev.xkmc.gensokyodanmaku.content.capability;

import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.world.entity.player.Player;

public record PvpDanmakuStatusToClient(
        int entityId,
        boolean active,
        int lives,
        int bombs,
        int power
) implements SerialPacketBase<PvpDanmakuStatusToClient> {

    public static PvpDanmakuStatusToClient status(int id, String name, int life, int bomb, int max1, int max2, Object spell) {
        return new PvpDanmakuStatusToClient(id, true, life, bomb, 0);
    }

    public static PvpDanmakuStatusToClient clearAll() {
        return new PvpDanmakuStatusToClient(-1, false, 0, 0, 0);
    }

    @Override
    public void handle(Player player) {
        PvpDanmakuStatusOverlay.update(this);
    }
}
