package vibe.liteming.gensokyodanmaku.compat.stg;

import vibe.liteming.gensokyodanmaku.compat.stg.control.ClassicControlClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/** Read-only client projection for scripts and client-side integrations. */
@OnlyIn(Dist.CLIENT)
public final class YHStgClient {

	private YHStgClient() {
	}

	public static boolean isClassicControlEnabled() {
		return ClassicControlClient.isEnabled();
	}

	public static String getControlMode() {
		return isClassicControlEnabled() ? "classic" : "modern";
	}
}
