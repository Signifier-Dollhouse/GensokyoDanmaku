package vibe.liteming.gensokyodanmaku.compat.danmaku;

import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import vibe.liteming.gensokyodanmaku.compat.stg.YHStgApi;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationContactGateway;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuProxyEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.EntitySpellProxyEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.VirtualDanmakuHolder;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellReplicaFilmItem;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellHash;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType;
import vibe.liteming.gensokyodanmaku.content.spell.replica.SpellReplicaService;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.MobSpellDriver;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.MobSpellManager;
import vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

/** Server-side danmaku capture transaction, independent of optional camera mods. */
public final class DanmakuCaptureService {
    public static final double DEFAULT_RANGE = 128.0;
    private DanmakuCaptureService() {}

    public static Capture collect(ServerPlayer player, float fovDegrees) {
        Capture capture = new Capture(player, frustum(player.getEyePosition(), player.getLookAngle(), fovDegrees));
        if (!(player.level() instanceof ServerLevel level) || CertificationContactGateway.blocksCapture(player)
                || YHStgApi.getBomb(player) < 1.0) return capture;
        AABB box = AABB.ofSize(player.getEyePosition(), DEFAULT_RANGE * 2, DEFAULT_RANGE * 2, DEFAULT_RANGE * 2);
        for (DanmakuProxyEntity proxy : level.getEntitiesOfClass(DanmakuProxyEntity.class, box)) {
            if (!proxy.isOwnedBy(player)) capture.scan(proxy, proxy.getSpellDefinitionId(), proxy.getDanmakuHolder());
            if (capture.size() >= limit()) return capture;
        }
        for (EntitySpellProxyEntity proxy : level.getEntitiesOfClass(EntitySpellProxyEntity.class, box)) {
            if (!proxy.isOwnedBy(player)) capture.scan(proxy, proxy.getSpellDefinitionId(), proxy.getDanmakuHolder());
            if (capture.size() >= limit()) return capture;
        }
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player)) {
            if (entity instanceof SpellCertificationEntity) continue;
            MobSpellDriver driver = MobSpellManager.getDriver(entity);
            if (driver != null) {
                capture.scan(driver, entity, driver.getSpellDefinitionId(), driver.captureSnapshot());
            }
            if (capture.size() >= limit()) return capture;
        }
        for (SimplifiedProjectile projectile : level.getEntitiesOfClass(SimplifiedProjectile.class, box,
                projectile -> projectile.getOwner() != player)) {
            capture.scan(projectile, projectile.getOwner() instanceof LivingEntity living ? living : null,
                    null, List.of(projectile));
            if (capture.size() >= limit()) return capture;
        }
        return capture;
    }

    public static CaptureOutcome commit(Capture capture) {
        if (capture == null || capture.size() == 0 || CertificationContactGateway.blocksCapture(capture.player)
                || YHStgApi.getBomb(capture.player) < 1.0) return CaptureOutcome.EMPTY;
        int erased = 0;
        var erasedSources = new java.util.HashMap<ResourceLocation, Integer>();
        for (Candidate candidate : capture.candidates) {
            if (!candidate.projectile.isValid() || CertificationContactGateway.blocksCapture(candidate.host)
                    || CertificationContactGateway.blocksCapture(candidate.projectile.getOwner())) continue;
            boolean removed = erase(capture.player, candidate.owner, candidate.projectile);
            if (removed) {
                erased++;
                if (candidate.source != null) erasedSources.merge(candidate.source, 1, Integer::sum);
            }
        }
        if (erased == 0) return CaptureOutcome.EMPTY;
        YHStgApi.addBomb(capture.player, -1.0);
        ItemStackAccess.advance(capture.player, erasedSources);
        return new CaptureOutcome(erased);
    }

    private static int limit() { return Math.max(1, YHModConfig.COMMON.spellReplicaRequiredDanmaku.get()); }
    private static Frustum frustum(Vec3 pos, Vec3 forward, float fov) { return new Frustum(pos, forward, fov); }

    public record CaptureOutcome(int erased) {
        public static final CaptureOutcome EMPTY = new CaptureOutcome(0);
        public boolean success() { return erased > 0; }
    }

    public static final class Capture {
        private final ServerPlayer player;
        private final Frustum frustum;
        private final List<Candidate> candidates = new ArrayList<>();
        private final IdentityHashMap<SimplifiedProjectile, Boolean> seen = new IdentityHashMap<>();
        private Capture(ServerPlayer player, Frustum frustum) { this.player = player; this.frustum = frustum; }
        private void scan(LivingEntity host, ResourceLocation source, VirtualDanmakuHolder holder) {
            scan(host, host, source, holder.snapshot());
        }
        private void scan(Object owner, LivingEntity host, ResourceLocation source, List<SimplifiedProjectile> projectiles) {
            if (CertificationContactGateway.blocksCapture(host)) return;
            for (SimplifiedProjectile projectile : projectiles) {
                if (candidates.size() >= limit() || !projectile.isValid() || seen.put(projectile, Boolean.TRUE) != null
                        || projectile.getOwner() == player || CertificationContactGateway.blocksCapture(projectile.getOwner())
                        || !frustum.contains(projectile.position())) continue;
                candidates.add(new Candidate(owner, host, projectile, source));
            }
        }
        public int size() { return candidates.size(); }
    }

    private record Candidate(Object owner, LivingEntity host, SimplifiedProjectile projectile, ResourceLocation source) {}

    private static boolean erase(ServerPlayer player, Object host, SimplifiedProjectile projectile) {
        if (host instanceof DanmakuProxyEntity proxy) return proxy.eraseDanmaku(projectile);
        if (host instanceof EntitySpellProxyEntity proxy) return proxy.eraseDanmaku(projectile);
        if (host instanceof MobSpellDriver driver) return driver.eraseCaptured(projectile);
        if (host instanceof SimplifiedProjectile entity) {
            entity.erase(player);
            return !entity.isValid();
        }
        return false;
    }

    private record Frustum(Vec3 pos, Vec3 forward, Vec3 right, Vec3 up, double tanHalf) {
        Frustum(Vec3 pos, Vec3 direction, float degrees) {
            this(pos, direction.normalize(), right(direction), up(direction), Math.tan(Math.toRadians(degrees / 2.0)));
        }
        private static Vec3 right(Vec3 direction) {
            Vec3 f = direction.normalize();
            Vec3 worldUp = Math.abs(f.y) > .99 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0);
            return f.cross(worldUp).normalize();
        }
        private static Vec3 up(Vec3 direction) { return right(direction).cross(direction.normalize()).normalize(); }
        boolean contains(Vec3 target) { Vec3 d = target.subtract(pos); double depth = d.dot(forward); if (depth <= 0) return false; double half = depth * tanHalf; return Math.abs(d.dot(right)) <= half && Math.abs(d.dot(up)) <= half; }
    }

    private static final class ItemStackAccess {
        static void advance(ServerPlayer player, java.util.Map<ResourceLocation, Integer> counts) {
            for (var stack : player.getInventory().items) if (advance(player, stack, counts)) return;
            for (var stack : player.getInventory().offhand) if (advance(player, stack, counts)) return;
        }
        private static boolean advance(ServerPlayer player, net.minecraft.world.item.ItemStack stack,
                                       java.util.Map<ResourceLocation, Integer> counts) {
            if (!(stack.getItem() instanceof SpellReplicaFilmItem)) return false;
            ResourceLocation source = SpellReplicaService.source(stack);
            if (source == null && counts.size() != 1) return true;
            if (source == null && !counts.isEmpty()) source = counts.keySet().iterator().next();
            var def = source == null ? null : SpellRegistry.get(source);
            if (def == null || def.itemForm.cardType() == SpellCardType.NON_SPELL) return true;
            try { SpellReplicaService.record(stack, source, SpellHash.canonicalHash(def), counts.getOrDefault(source, 0), limit()); }
            catch (RuntimeException ignored) { return true; }
            SpellReplicaService.markInventoryChanged(player);
            if (SpellReplicaService.isComplete(stack)) SpellReplicaService.completeIntoDraft(player, stack);
            return true;
        }
    }
}
