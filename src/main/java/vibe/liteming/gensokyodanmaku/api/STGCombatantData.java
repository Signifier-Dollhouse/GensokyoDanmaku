package vibe.liteming.gensokyodanmaku.api;

import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;
import net.minecraft.world.entity.LivingEntity;

@SerialClass
public class STGCombatantData implements ISTGCombatant {

    private transient LivingEntity holder;

    @SerialField
    public int lives = 3;
    @SerialField
    public int maxLives = 3;
    @SerialField
    public int bombs = 2;
    @SerialField
    public double power = 1.0;
    @SerialField
    public int grazeCount = 0;
    @SerialField
    public boolean inDuel = false;
    @SerialField
    public int invulnerableTicks = 0;

    public STGCombatantData() {
    }

    public STGCombatantData(LivingEntity holder) {
        this.holder = holder;
    }

    public void bind(LivingEntity holder) {
        this.holder = holder;
    }

    @Override
    public LivingEntity getEntity() {
        return holder;
    }

    @Override
    public int getLives() {
        return lives;
    }

    @Override
    public void setLives(int lives) {
        this.lives = Math.max(0, lives);
    }

    @Override
    public int getMaxLives() {
        return maxLives;
    }

    @Override
    public int getBombs() {
        return bombs;
    }

    @Override
    public void setBombs(int bombs) {
        this.bombs = Math.max(0, bombs);
    }

    @Override
    public double getPower() {
        return power;
    }

    @Override
    public void setPower(double power) {
        this.power = Math.max(0.0, power);
    }

    @Override
    public int getGrazeCount() {
        return grazeCount;
    }

    @Override
    public void addGraze(int count) {
        this.grazeCount += count;
    }

    @Override
    public boolean isInDuel() {
        return inDuel;
    }

    @Override
    public void setInDuel(boolean inDuel) {
        this.inDuel = inDuel;
    }

    @Override
    public boolean triggerMiss() {
        if (invulnerableTicks > 0) {
            return false;
        }
        if (lives > 0) {
            lives--;
            invulnerableTicks = 60; // 3 秒无敌重生保护
            return true;
        }
        return false;
    }

    public void tick() {
        if (invulnerableTicks > 0) {
            invulnerableTicks--;
        }
    }
}
