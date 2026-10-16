package dev.xkmc.gensokyodanmaku.init;

import dev.xkmc.gensokyodanmaku.content.capability.GrazeCapability;
import dev.xkmc.gensokyodanmaku.init.data.YHModConfig;
import dev.xkmc.gensokyodanmaku.init.registrate.YHEffects;
import dev.xkmc.l2core.capability.player.PlayerCapabilityNetworkHandler;
import dev.xkmc.l2core.init.reg.registrate.L2Registrate;
import dev.xkmc.l2core.init.reg.simple.AttReg;
import dev.xkmc.l2core.init.reg.simple.AttVal;
import dev.xkmc.l2core.init.reg.simple.Reg;
import dev.xkmc.l2core.serial.config.ConfigTypeEntry;
import dev.xkmc.l2core.serial.config.PacketHandlerWithConfig;
import dev.xkmc.gensokyodanmaku.content.spell.spellcircle.SpellCircleConfig;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(GensokyoDanmaku.MODID)
public class GensokyoDanmaku {

    public static final Logger LOGGER = LogManager.getLogger();
    public static final String MODID = "gensokyo_danmaku";
    public static final Reg REG = new Reg(MODID);
    public static final L2Registrate REGISTRATE = new L2Registrate(MODID);
    public static final PacketHandlerWithConfig HANDLER = GDMPackets.build();
    public static final ConfigTypeEntry<SpellCircleConfig> SPELL =
            new ConfigTypeEntry<>(HANDLER, "spell_circle", SpellCircleConfig.class);



    public static final AttReg ATTACHMENT = AttReg.of(REG);
    public static final AttVal.PlayerVal<GrazeCapability> GRAZE = ATTACHMENT.player("stg_data",
            GrazeCapability.class, GrazeCapability::new, PlayerCapabilityNetworkHandler::new);

    public GensokyoDanmaku(IEventBus modEventBus, ModContainer modContainer) {
                modEventBus.addListener(this::setup);
        REGISTRATE.registerEventListeners(modEventBus);
        YHEffects.register();
        modContainer.registerConfig(ModConfig.Type.CLIENT, YHModConfig.CLIENT_SPEC);
        modContainer.registerConfig(ModConfig.Type.COMMON, YHModConfig.COMMON_SPEC);
        NeoForge.EVENT_BUS.register(this);
    }

    public static ResourceLocation loc(String id) {
        return ResourceLocation.fromNamespaceAndPath(MODID, id);
    }

    private void setup(FMLCommonSetupEvent event) {
        LOGGER.info("Gensokyo Danmaku STG Core initialized.");
    }
}
