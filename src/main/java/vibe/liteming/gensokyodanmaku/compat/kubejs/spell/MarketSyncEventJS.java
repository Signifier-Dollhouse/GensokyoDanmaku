package vibe.liteming.gensokyodanmaku.compat.kubejs.spell;

import dev.latvian.mods.kubejs.event.KubeEvent;
import vibe.liteming.gensokyodanmaku.content.spell.market.SpellMarketServerManager;

public class MarketSyncEventJS implements KubeEvent {

	public final String jobId;
	public final SpellMarketServerManager.SyncResult result;

	public MarketSyncEventJS(String jobId, SpellMarketServerManager.SyncResult result) {
		this.jobId = jobId;
		this.result = result;
	}
}
