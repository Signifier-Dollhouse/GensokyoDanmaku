package vibe.liteming.gensokyodanmaku.compat.ysm;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterRenderer;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.registrate.YHEffects;
import vibe.liteming.gensokyodanmaku.content.effect.BeatenMobState;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Predicate;

/** Optional public OYSM API; only the spell shooter claims host rendering. */
@EventBusSubscriber(modid = GensokyoDanmaku.MODID, value = Dist.CLIENT)
public final class YSMClientCompat {
    private static int delegatedRenderDepth;
    private static boolean probed, registered;
    private static Class<?> api;
    private static Method render, binding, resolve, path;
    private YSMClientCompat() {}

    public static boolean isLoaded() {
        if (!probed) {
            probed = true;
            try {
                var candidate = Class.forName("rip.ysm.api.client.ExternalModelRenderAPI");
                render = candidate.getMethod("render", Entity.class, String.class, String.class, String.class,
                        float.class, float.class, float.class, PoseStack.class, MultiBufferSource.class, int.class);
                binding = Class.forName("rip.ysm.api.entity.EntityModelBindingAPI").getMethod("effective", Entity.class);
                resolve = candidate.getMethod("resolve", String.class);
                path = Class.forName("rip.ysm.api.ModelReference").getMethod("path");
                api = candidate;
            } catch (ReflectiveOperationException | LinkageError ignored) { api = null; }
        }
        return api != null;
    }
    public static boolean isDelegatingRender() { return delegatedRenderDepth > 0; }
    @SubscribeEvent public static void beforeFrame(RenderFrameEvent.Pre event) { register(); }
    public static void register() {
        if (registered || !isLoaded()) return;
        // Retry only on a later startup when the optional API is absent/incompatible.
        registered = true;
        try {
            var presentation = Class.forName("rip.ysm.api.client.EntityPresentationClientAPI");
            Constructor<?> value = Class.forName("rip.ysm.api.client.EntityPresentationClientAPI$Presentation")
                    .getConstructor(String.class, String.class, String.class, Map.class, boolean.class);
            Predicate<EntityRenderer<?>> host = renderer -> renderer instanceof ShooterRenderer<?>;
            BiFunction<Entity, String, Object> provider = (entity, model) -> {
                if (!(entity instanceof LivingEntity living)) return null;
                String hint = animationHint(living);
                if (hint.isBlank()) return null;
                try { return value.newInstance(hint, "", "", Map.of(), living.hasEffect(YHEffects.BEATEN.holder())); }
                catch (ReflectiveOperationException | LinkageError ignored) { return null; }
            };
            // Install the provider first: a failed host claim retains OYSM's generic renderer.
            presentation.getMethod("registerProvider", String.class, BiFunction.class).invoke(null, GensokyoDanmaku.MODID, provider);
            presentation.getMethod("registerHostRenderer", String.class, Predicate.class).invoke(null, GensokyoDanmaku.MODID, host);
        } catch (ReflectiveOperationException | LinkageError ignored) { }
    }
    static String animationHint(LivingEntity entity) {
        if (entity instanceof Player && entity.hasEffect(YHEffects.BEATEN.holder()))
            return "special=beaten_prone+prone+climbing+climb+sleep sleep";
        if (entity.hasEffect(YHEffects.BEATEN.holder()))
            return switch (BeatenMobState.phase(entity)) {
                case BeatenMobState.DEFEAT -> "special=beaten_defeat+defeat+death+die+attacked";
                case BeatenMobState.FALLING -> "special=beaten_falling+falling+fall+fly";
                case BeatenMobState.PRONE -> "special=beaten_prone+prone+climbing+climb+sleep sleep";
                default -> "";
            };
        String authored = YsmAnimationHints.normalize(YsmSpellHintClient.animationOverride(entity), key -> key);
        if (!(entity instanceof YsmRenderOverrideTarget)) return authored;
        String movement = entity.isNoGravity() ? "fly" : entity.onGround()
                ? (entity.getDeltaMovement().horizontalDistanceSqr() > Math.pow(vibe.liteming.gensokyodanmaku.init.data.YHModConfig.COMMON.modelPresentationWalkSpeed.get(), 2) ? "walk" : "calm") : "";
        return (movement + " " + authored).trim();
    }
    public static boolean delegateRender(LivingEntity entity, float yaw, float tick, PoseStack pose, MultiBufferSource buffer, int light) {
        if (!isLoaded() || isDelegatingRender()) return false;
        register();
        String model = entity instanceof YsmRenderOverrideTarget target ? target.getYsmModelOverride() : "";
        String texture = entity instanceof YsmRenderOverrideTarget target ? target.getYsmTextureOverride() : "";
        try {
            var selected = (CompoundTag) binding.invoke(null, entity);
            if (model.isBlank()) model = selected.getString("model");
            if (texture.isBlank()) texture = selected.getString("texture");
            if (model.isBlank()) return false;
            delegatedRenderDepth++;
            try { return Boolean.TRUE.equals(render.invoke(null, entity, model, texture, animationHint(entity),
                    yaw, entity.getXRot(), tick, pose, buffer, light)); }
            finally { delegatedRenderDepth--; }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { return false; }
    }
    @SuppressWarnings("unchecked")
    private static List<String> catalog(String method, String model) {
        if (!isLoaded()) return List.of();
        try {
            Object result = model == null ? api.getMethod(method).invoke(null)
                    : api.getMethod(method, String.class).invoke(null, model);
            return List.copyOf((List<String>) result);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { return List.of(); }
    }
    public static List<String> loadedModelIds() { return catalog("getLoadedModelReferences", null); }
    public static List<String> loadedAnimationNames(String model) { return catalog("getModelAnimationNames", model); }
    public static List<String> loadedTextureNames(String model) { return catalog("getModelTextureNames", model); }
    public static void forget(Entity entity) {
        if (!isLoaded()) return;
        try { api.getMethod("forget", Entity.class).invoke(null, entity); }
        catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { }
    }
    public static String modelReference(String model) {
        if (isLoaded()) try {
            var reference = ((Optional<?>) resolve.invoke(null, model)).orElse(null);
            if (reference != null) return (String) path.invoke(reference);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { }
        return model;
    }
}
