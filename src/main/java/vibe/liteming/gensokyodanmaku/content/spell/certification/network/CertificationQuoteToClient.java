package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationQuote;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.world.entity.player.Player;

public record CertificationQuoteToClient(
		String quoteId,
		String definitionHash,
		int durationTicks,
		double arenaHalfSize,
		long startCostUnits,
		long issueCostUnits,
		long castCostUnits,
		long nodeCostUnits,
		long totalSpawnUpperBound,
		long projectileTicks,
		int maxSpawnPerTick,
		int peakAliveUpperBound,
		long hookExecutionUpperBound,
		int rewardDurationTicks,
		int spellHp,
		int specialNodeQuota,
		int ordinaryNodes,
		int freeNodeCount,
		int experimentalNodes,
		int operatorOnlyNodes,
		int maxSpawnBudget,
		int maxPeakBudget,
		long maxProjectileTicksBudget,
		long maxHookExecutionsBudget,
		String capabilities
) implements SerialPacketBase<CertificationQuoteToClient> {

	public CertificationQuoteToClient(CertificationQuote quote) {
		this(
				quote.quoteId(),
				quote.definitionHash(),
				quote.durationTicks(),
				quote.arenaHalfSize(),
				quote.startCostUnits(),
				quote.issueCostUnits(),
				quote.castCostUnits(),
				quote.draftBudget().nodeCostUnits(quote.nodeSummary()),
				quote.analysis().totalSpawnUpperBound(),
				quote.analysis().projectileTicks(),
				quote.analysis().maxSpawnPerTick(),
				quote.analysis().peakAliveUpperBound(),
				quote.analysis().hookExecutionUpperBound(),
				quote.rewardDurationTicks(),
				quote.spellHp(),
				quote.specialNodeQuota(),
				quote.nodeSummary().ordinaryNodes(),
				quote.draftBudget().freeNodeCount(),
				quote.nodeSummary().experimentalNodes(),
				quote.nodeSummary().operatorOnlyNodes(),
				quote.maxSpawnPerTickBudget(),
				quote.draftBudget().maxPeakAlive(),
				quote.draftBudget().maxProjectileTicks(),
				quote.draftBudget().maxHookExecutions(),
				quote.analysis().requiredCapabilities().toString()
		);
	}

	@Override
	public void handle(Player player) {
		CertificationClientHandler.acceptQuote(this);
	}
}
