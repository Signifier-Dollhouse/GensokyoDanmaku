package vibe.liteming.gensokyodanmaku.init;

import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.spell.game.BuiltinSpellCards;
import vibe.liteming.gensokyodanmaku.content.spell.spellcircle.SpellCircleConfig;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import vibe.liteming.gensokyodanmaku.init.registrate.GDMEntities;
import vibe.liteming.gensokyodanmaku.init.registrate.GDMItems;
import vibe.liteming.gensokyodanmaku.init.registrate.YHAttributes;
import vibe.liteming.gensokyodanmaku.init.registrate.YHEffects;
import vibe.liteming.gensokyodanmaku.init.registrate.YHSounds;
import dev.xkmc.l2core.capability.player.PlayerCapabilityNetworkHandler;
import dev.xkmc.l2core.init.reg.registrate.L2Registrate;
import dev.xkmc.l2core.init.reg.simple.AttReg;
import dev.xkmc.l2core.init.reg.simple.AttVal;
import dev.xkmc.l2core.init.reg.simple.Reg;
import dev.xkmc.l2core.serial.config.ConfigTypeEntry;
import dev.xkmc.l2core.serial.config.PacketHandlerWithConfig;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(GensokyoDanmaku.MODID)
public class GensokyoDanmaku {

    public static final Logger LOGGER = LogManager.getLogger();
    public static final String MODIDKey = "gensokyo_danmaku";
    public static final String MODID = MODIDKey;
    public static final Reg REG = new Reg(MODID);
    public static final L2Registrate REGISTRATE = new L2Registrate(MODID);
    public static final PacketHandlerWithConfig HANDLER = GDMPackets.build();
    public static final ConfigTypeEntry<SpellCircleConfig> SPELL
            = new ConfigTypeEntry<>(HANDLER, "spell_circle", SpellCircleConfig.class);

    public static final AttReg ATTACHMENT = AttReg.of(REG);
    public static final AttVal.PlayerVal<GrazeCapability> GRAZE = ATTACHMENT.player("stg_data",
            GrazeCapability.class, GrazeCapability::new, PlayerCapabilityNetworkHandler::new);

    public GensokyoDanmaku(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::setup);
        // Note: L2Registrate constructor automatically registers event listeners to modEventBus via ModContainerHack.
        // Calling REGISTRATE.registerEventListeners(reg) here duplicates the listeners and causes duplicate key crashes.
        var recipes = net.neoforged.neoforge.registries.DeferredRegister.create(net.minecraft.core.registries.Registries.RECIPE_SERIALIZER, MODID);
        recipes.register("spell_draft", () -> vibe.liteming.gensokyodanmaku.content.spell.item.SpellDraftRecipe.Serializer.INSTANCE);
        recipes.register(modEventBus);
        GDMItems.register();
        vibe.liteming.gensokyodanmaku.init.registrate.GDMBullets.register();
        GDMEntities.register();
        YHAttributes.register();
        YHSounds.register();
        YHEffects.register();

        modContainer.registerConfig(ModConfig.Type.CLIENT, YHModConfig.CLIENT_SPEC);
        modContainer.registerConfig(ModConfig.Type.COMMON, YHModConfig.COMMON_SPEC);
    }

    public static ResourceLocation loc(String id) {
        return ResourceLocation.fromNamespaceAndPath(MODID, id);
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            BuiltinSpellCards.registerDefaults();
            LOGGER.info("Gensokyo Danmaku STG Core initialized with {} built-in spell definitions.",
                    vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry.size());
        });
    }
}
