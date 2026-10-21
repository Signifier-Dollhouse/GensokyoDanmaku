package vibe.liteming.gensokyodanmaku.init.registrate;

import com.tterrag.registrate.util.entry.EntityEntry;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuProxyEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.EntitySpellProxyEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.TextDanmakuEntity;
import vibe.liteming.gensokyodanmaku.client.render.danmaku.TextDanmakuRenderer;
import vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterEntity;
import vibe.liteming.gensokyodanmaku.client.render.danmaku.ItemBulletRenderer;
import vibe.liteming.gensokyodanmaku.client.render.danmaku.ItemLaserRenderer;
import vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterRenderer;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.world.entity.MobCategory;

public class GDMEntities {

	public static final EntityEntry<ShooterEntity> SHOOTER;
	public static final EntityEntry<DanmakuProxyEntity> DANMAKU_PROXY;
	public static final EntityEntry<EntitySpellProxyEntity> ENTITY_SPELL_PROXY;
	public static final EntityEntry<RuntimeDanmakuBulletEntity> RUNTIME_DANMAKU;
	public static final EntityEntry<RuntimeDanmakuLaserEntity> RUNTIME_LASER;
	public static final EntityEntry<TextDanmakuEntity> TEXT_DANMAKU;
	public static final EntityEntry<vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity> SPELL_CERTIFICATION;

	static {
		SHOOTER = GensokyoDanmaku.REGISTRATE
				.<ShooterEntity>entity("shooter", ShooterEntity::new, MobCategory.MISC)
				.attributes(ShooterEntity::createAttributes)
				.renderer(() -> ShooterRenderer::new)
				.register();
		DANMAKU_PROXY = GensokyoDanmaku.REGISTRATE
				.<DanmakuProxyEntity>entity("danmaku_proxy", DanmakuProxyEntity::new, MobCategory.MISC)
				.properties(e -> e.sized(0.1f, 0.1f).clientTrackingRange(10).updateInterval(2).noSave())
				.attributes(DanmakuProxyEntity::createAttributes)
				.renderer(() -> vibe.liteming.gensokyodanmaku.client.render.NothingRenderer::new)
				.register();
		ENTITY_SPELL_PROXY = GensokyoDanmaku.REGISTRATE
				.<EntitySpellProxyEntity>entity("entity_spell_proxy", EntitySpellProxyEntity::new, MobCategory.MISC)
				.properties(e -> e.sized(0.1f, 0.1f).clientTrackingRange(10).updateInterval(2))
				.attributes(EntitySpellProxyEntity::createAttributes)
				.renderer(() -> vibe.liteming.gensokyodanmaku.client.render.NothingRenderer::new)
				.register();
		RUNTIME_DANMAKU = GensokyoDanmaku.REGISTRATE
				.<RuntimeDanmakuBulletEntity>entity("runtime_danmaku", RuntimeDanmakuBulletEntity::new, MobCategory.MISC)
				.properties(e -> e.sized(0.4f, 0.4f).clientTrackingRange(4).updateInterval(1 << 16))
				.renderer(() -> ItemBulletRenderer::new)
				.register();
		RUNTIME_LASER = GensokyoDanmaku.REGISTRATE
				.<RuntimeDanmakuLaserEntity>entity("runtime_laser", RuntimeDanmakuLaserEntity::new, MobCategory.MISC)
				.properties(e -> e.sized(0.4f, 0.4f).clientTrackingRange(4).updateInterval(1 << 16))
				.renderer(() -> ItemLaserRenderer::new)
				.register();
		TEXT_DANMAKU = GensokyoDanmaku.REGISTRATE
				.<TextDanmakuEntity>entity("text_danmaku", TextDanmakuEntity::new, MobCategory.MISC)
				.properties(e -> e.sized(0.4f, 0.4f).clientTrackingRange(4).updateInterval(1 << 16))
				.renderer(() -> TextDanmakuRenderer::new)
				.register();
		SPELL_CERTIFICATION = GensokyoDanmaku.REGISTRATE
				.<vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity>entity("spell_certification", vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity::new, MobCategory.MISC)
				.properties(e -> e.sized(0.8f, 1.8f).clientTrackingRange(10).updateInterval(2).noSave())
				.attributes(vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity::createAttributes)
				.renderer(() -> vibe.liteming.gensokyodanmaku.client.render.NothingRenderer::new)
				.register();
	}

	public static void register() {
	}
}
