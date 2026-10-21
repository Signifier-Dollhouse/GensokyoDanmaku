package vibe.liteming.gensokyodanmaku.content.spell.action;

import vibe.liteming.gensokyodanmaku.content.spell.spellcard.LivingCardHolder;
import dev.xkmc.danmakuapi.api.DanmakuBullet;
import dev.xkmc.danmakuapi.api.DanmakuLaser;

import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.danmakuapi.content.entity.ItemBulletEntity;
import dev.xkmc.danmakuapi.content.entity.ItemLaserEntity;
import vibe.liteming.gensokyodanmaku.content.spell.definition.DanmakuColor;
import vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterData;
import vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterEntity;
import dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder;
import dev.xkmc.danmakuapi.content.spell.spellcard.SpellCard;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Wraps a CardHolder to override center() and forward() with the position/direction
 * of an expired danmaku. Used by DataDrivenTrailAction to execute onExpiry actions
 * from the danmaku's final position rather than the boss's position.
 */
public class TrailCardHolder implements LivingCardHolder {

	private final CardHolder delegate;
	private final Vec3 position;
	private final Vec3 direction;
	private final HitType hitType;
	@Nullable
	private final Entity hitEntity;

	public TrailCardHolder(CardHolder delegate, Vec3 position, Vec3 direction) {
		this(delegate, position, direction, HitType.NONE, null);
	}

	public TrailCardHolder(CardHolder delegate, Vec3 position, Vec3 direction,
			HitType hitType, @Nullable Entity hitEntity) {
		this.delegate = delegate;
		this.position = position;
		this.direction = direction.lengthSqr() > 1e-8 ? direction.normalize() : new Vec3(0, 0, 1);
		this.hitType = hitType;
		this.hitEntity = hitEntity;
	}

	public CardHolder delegate() {
		return delegate;
	}

	public HitType hitType() {
		return hitType;
	}

	@Nullable
	public Entity hitEntity() {
		return hitEntity;
	}

	@Override
	public Vec3 center() {
		return position;
	}

	@Override
	public Vec3 forward() {
		return direction;
	}

	@Override
	@Nullable
	public Vec3 target() {
		return delegate.target();
	}

	@Override
	public RandomSource random() {
		return delegate.random();
	}

	@Override
	public ItemBulletEntity prepareDanmaku(int life, Vec3 vec, DanmakuBullet type, DyeColor color) {
		return delegate.prepareDanmaku(life, vec, type, color);
	}

	@Override
	public ItemLaserEntity prepareLaser(int life, Vec3 pos, Vec3 vec, float len, DanmakuLaser type, DyeColor color) {
		return delegate.prepareLaser(life, pos, vec, len, type, color);
	}

	@Override
	public void shoot(dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile danmaku) {
		delegate.shoot(danmaku);
	}

	@Override
	public vibe.liteming.gensokyodanmaku.content.entity.danmaku.TextDanmakuEntity prepareTextDanmaku(
			int life, Vec3 pos, Vec3 dir, float size, String text, int textColor) {
		return delegate instanceof LivingCardHolder living
				? living.prepareTextDanmaku(life, pos, dir, size, text, textColor)
				: LivingCardHolder.super.prepareTextDanmaku(life, pos, dir, size, text, textColor);
	}

	@Override
	public LivingEntity self() {
		return delegate.self();
	}

	public double casterPower() {
        return self() instanceof net.minecraft.world.entity.player.Player player
                ? vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper.getEffectivePowerLevel(player) : 0;
    }
    @Override public LivingEntity shooter() {
        return delegate instanceof LivingCardHolder living ? living.shooter() : delegate.self();
    }
    @Override public float getDamage(DanmakuBullet type) {
        return delegate instanceof LivingCardHolder living ? living.getDamage(type) : type.damage();
    }
    @Override public float getDamage(DanmakuLaser type) {
        return delegate instanceof LivingCardHolder living ? living.getDamage(type) : type.damage();
    }
    @Override public void shoot(ShooterEntity shooter) {
        if (delegate instanceof LivingCardHolder living) living.shoot(shooter);
        else LivingCardHolder.super.shoot(shooter);
    }

	@Override
	public DamageSource getDanmakuDamageSource(IDanmakuEntity danmaku) {
		return delegate.getDanmakuDamageSource(danmaku);
	}

	@Override
	@Nullable
	public Vec3 targetVelocity() {
		return delegate.targetVelocity();
	}

	public ShooterEntity prepareShooter(ShooterData data, SpellCard spell) {
		return delegate instanceof LivingCardHolder living ? living.prepareShooter(data, spell)
                : LivingCardHolder.super.prepareShooter(data, spell);
	}

	@Nullable
	public LivingEntity targetEntity() {
		if (delegate instanceof LivingCardHolder lch) return lch.targetEntity();
		return null;
	}



	public enum HitType {
		NONE,
		ENTITY,
		BLOCK
	}

}
