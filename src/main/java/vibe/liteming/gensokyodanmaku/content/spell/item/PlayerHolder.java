package vibe.liteming.gensokyodanmaku.content.spell.item;

import dev.xkmc.danmakuapi.api.DanmakuBullet;
import dev.xkmc.danmakuapi.api.DanmakuLaser;
import dev.xkmc.danmakuapi.content.spell.item.ItemSpell;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import vibe.liteming.gensokyodanmaku.content.spell.spellcard.LivingCardHolder;
import vibe.liteming.gensokyodanmaku.mixin.ItemSpellCacheAccessor;

/** YH player holder over GD runtime entities, retaining the API-owned spell cache. */
public record PlayerHolder(Player player, Vec3 dir, ItemSpell spell, @Nullable LivingEntity targeted)
        implements LivingCardHolder {
    @Override public LivingEntity self() { return player; }
    @Override public LivingEntity shooter() { return player; }
    @Override public @Nullable LivingEntity targetEntity() { return targeted; }
    @Override public double casterPower() { return vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper.getEffectivePowerLevel(player); }
    @Override public @Nullable Vec3 target() { return spell.targetPos; }
    @Override public Vec3 forward() {
        var target = target();
        if (target == null) return spell.dir;
        var delta = target.subtract(center());
        return delta.lengthSqr() < 1e-6 ? spell.dir : delta.normalize();
    }
    @Override public float getDamage(DanmakuBullet type) { return type.damage(); }
    @Override public float getDamage(DanmakuLaser type) { return type.damage(); }
    @Override public void shoot(SimplifiedProjectile projectile) {
        // Keep this holder as callback context; the API holder would overwrite it
        // and lose GD's shooter/target and per-type damage behavior.
        if (projectile instanceof dev.xkmc.danmakuapi.content.entity.ItemBulletEntity bullet && bullet.afterExpiry != null)
            bullet.afterExpiry.setup(this);
        ((ItemSpellCacheAccessor) spell).gensokyoDanmaku$getCache().add(projectile);
        LivingCardHolder.super.shoot(projectile);
    }
}
