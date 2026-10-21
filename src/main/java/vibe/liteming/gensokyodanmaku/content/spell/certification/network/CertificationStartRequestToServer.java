package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import dev.xkmc.l2serial.network.SerialPacketBase;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationManager;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationQuote;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationService;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellStorage;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.init.data.YHLangData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import java.util.Arrays;
import java.util.WeakHashMap;
import java.util.Map;

public record CertificationStartRequestToServer(String quoteId, byte[] snapshotPng, boolean freshSnapshot, int chunkIndex, int totalChunks)
		implements SerialPacketBase<CertificationStartRequestToServer> {
	// NeoForge limits serverbound custom payloads to 32 KiB; a PNG card face
	// can exceed that even at 84x128. Keep the original start transaction after assembly.
	public static final int SNAPSHOT_CHUNK_BYTES = 16384;
	private static final int MAX_SNAPSHOT_CHUNKS = 64;
	private static final Map<ServerPlayer, Assembly> ASSEMBLIES = new WeakHashMap<>();

	private static final class Assembly {
		final String quoteId;
		final byte[][] chunks;
		final boolean fresh;
		Assembly(String quoteId, int count, boolean fresh) {
			this.quoteId = quoteId;
			this.chunks = new byte[count][];
			this.fresh = fresh;
		}
	}

	public CertificationStartRequestToServer(String quoteId, byte[] snapshotPng, boolean freshSnapshot) {
		this(quoteId, snapshotPng == null ? new byte[0] : snapshotPng, freshSnapshot, 0, 1);
	}

	public java.util.List<CertificationStartRequestToServer> chunks() {
		if (snapshotPng.length <= SNAPSHOT_CHUNK_BYTES) return java.util.List.of(this);
		int count = (snapshotPng.length + SNAPSHOT_CHUNK_BYTES - 1) / SNAPSHOT_CHUNK_BYTES;
		if (count > MAX_SNAPSHOT_CHUNKS) throw new IllegalArgumentException("Card snapshot is too large");
		var packets = new java.util.ArrayList<CertificationStartRequestToServer>(count);
		for (int i = 0; i < count; i++) {
			packets.add(new CertificationStartRequestToServer(quoteId,
					Arrays.copyOfRange(snapshotPng, i * SNAPSHOT_CHUNK_BYTES,
							Math.min(snapshotPng.length, (i + 1) * SNAPSHOT_CHUNK_BYTES)), freshSnapshot, i, count));
		}
		return packets;
	}

	public CertificationStartRequestToServer(String quoteId) { this(quoteId, new byte[0], false); }
	public CertificationStartRequestToServer(String quoteId, byte[] snapshotPng) { this(quoteId, snapshotPng, false); }
	@Override
	public void handle(Player recipient) {
		if (!(recipient instanceof ServerPlayer player)) return;
		CertificationQuote quote = CertificationManager.INSTANCE.getQuote(player);
		if (quote == null || !quote.quoteId().equals(quoteId)) {
			ASSEMBLIES.remove(player);
			player.displayClientMessage(YHLangData.CERT_START_FAIL.get(
					YHLangData.CERT_START_QUOTE_EXPIRED.get()), false);
			return;
		}
		if (totalChunks > 1) {
			if (totalChunks > MAX_SNAPSHOT_CHUNKS || chunkIndex < 0 || chunkIndex >= totalChunks
					|| snapshotPng == null || snapshotPng.length > SNAPSHOT_CHUNK_BYTES) return;
			var assembly = ASSEMBLIES.get(player);
			if (assembly == null || !assembly.quoteId.equals(quoteId)) {
				assembly = new Assembly(quoteId, totalChunks, freshSnapshot);
				ASSEMBLIES.put(player, assembly);
			}
			if (assembly.chunks.length != totalChunks || assembly.fresh != freshSnapshot) return;
			assembly.chunks[chunkIndex] = snapshotPng;
			int length = 0;
			for (byte[] part : assembly.chunks) {
				if (part == null) return;
				length += part.length;
			}
			byte[] png = new byte[length];
			int offset = 0;
			for (byte[] part : assembly.chunks) {
				System.arraycopy(part, 0, png, offset, part.length);
				offset += part.length;
			}
			ASSEMBLIES.remove(player);
			new CertificationStartRequestToServer(quoteId, png, freshSnapshot).start(player, quote);
			return;
		}
		if (totalChunks != 1 || chunkIndex != 0 || snapshotPng == null
				|| snapshotPng.length > SNAPSHOT_CHUNK_BYTES) return;
		ASSEMBLIES.remove(player);
		start(player, quote);
	}

	private void start(ServerPlayer player, CertificationQuote quote) {
		if (freshSnapshot && snapshotPng != null && snapshotPng.length > 0) {
			DynamicSpellItem.setCardFaceRefreshRequired(CertificationService.findUnfinishedDraft(
					player, quote.healthPlan().rootDefinition().id), false);
		}
		if (!CertificationService.start(player, quote)) {
			player.displayClientMessage(YHLangData.CERT_START_FAIL.get(
					YHLangData.CERT_START_REJECTED.get()), false);
		} else if (snapshotPng != null && snapshotPng.length > 0) {
			CertifiedSpellStorage.saveSnapshot(player.server, quote.definitionHash(), snapshotPng);
		}
	}
}
