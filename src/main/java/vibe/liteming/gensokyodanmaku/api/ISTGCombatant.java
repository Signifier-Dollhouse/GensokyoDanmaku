package vibe.liteming.gensokyodanmaku.api;

import net.minecraft.world.entity.LivingEntity;

public interface ISTGCombatant {

    LivingEntity getEntity();

    int getLives();

    void setLives(int lives);

    int getMaxLives();

    int getBombs();

    void setBombs(int bombs);

    double getPower();

    void setPower(double power);

    int getGrazeCount();

    void addGraze(int count);

    boolean isInDuel();

    void setInDuel(boolean inDuel);

    boolean triggerMiss();
}
