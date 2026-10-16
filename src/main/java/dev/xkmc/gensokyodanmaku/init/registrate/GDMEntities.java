package dev.xkmc.gensokyodanmaku.init.registrate;

import com.tterrag.registrate.util.entry.EntityEntry;
import dev.xkmc.gensokyodanmaku.content.entity.danmaku.DanmakuProxyEntity;
import dev.xkmc.gensokyodanmaku.content.entity.danmaku.EntitySpellProxyEntity;
import dev.xkmc.gensokyodanmaku.content.spell.shooter.ShooterEntity;
import dev.xkmc.gensokyodanmaku.content.spell.shooter.ShooterRenderer;
import dev.xkmc.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.world.entity.MobCategory;

public class GDMEntities {

	public static final EntityEntry<ShooterEntity> SHOOTER;
	public static final EntityEntry<DanmakuProxyEntity> DANMAKU_PROXY;
	public static final EntityEntry<EntitySpellProxyEntity> ENTITY_SPELL_PROXY;

	static {
		SHOOTER = GensokyoDanmaku.REGISTRATE
				.<ShooterEntity>entity("shooter", ShooterEntity::new, MobCategory.MISC)
				.renderer(() -> ShooterRenderer::new)
				.register();
		DANMAKU_PROXY = GensokyoDanmaku.REGISTRATE
				.<DanmakuProxyEntity>entity("danmaku_proxy", DanmakuProxyEntity::new, MobCategory.MISC)
				.attributes(DanmakuProxyEntity::createAttributes)
				.register();
		ENTITY_SPELL_PROXY = GensokyoDanmaku.REGISTRATE
				.<EntitySpellProxyEntity>entity("entity_spell_proxy", EntitySpellProxyEntity::new, MobCategory.MISC)
				.attributes(EntitySpellProxyEntity::createAttributes)
				.register();
	}

	public static void register() {
	}
}
