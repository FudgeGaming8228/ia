package com.fudgegaming8228.ia.winter;

import com.fudgegaming8228.ia.command.WinterCommands;
import com.fudgegaming8228.ia.config.WinterConfig;
import com.fudgegaming8228.ia.network.WinterNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

public final class WinterProgressionManager {
	private static final int PERIODIC_SYNC_INTERVAL = 100;

	private WinterProgressionManager() {
	}

	public static void init() {
		TickEvent.ServerTickEvent.Pre.BUS.addListener(WinterProgressionManager::onServerTickPre);
		TickEvent.ServerTickEvent.Post.BUS.addListener(WinterProgressionManager::onServerTickPost);
		PlayerEvent.PlayerLoggedInEvent.BUS.addListener(event -> syncIfServerPlayer(event.getEntity()));
		PlayerEvent.PlayerRespawnEvent.BUS.addListener(event -> syncIfServerPlayer(event.getEntity()));
		PlayerEvent.PlayerChangedDimensionEvent.BUS.addListener(event -> syncIfServerPlayer(event.getEntity()));
		WinterCommands.init();
	}

	public static WinterSavedData getData(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(WinterSavedData.TYPE);
	}

	public static Status status(MinecraftServer server) {
		WinterSavedData data = getData(server);
		long totalTicks = WinterConfig.totalDurationTicks();
		boolean advancing = shouldAdvance(server, data);
		double progress = data.progress(totalTicks);
		return new Status(
			data.activeTicks(),
			totalTicks,
			progress,
			WinterStage.fromProgress(progress),
			data.administrativelyPaused(),
			advancing,
			data.weatherState() == WinterWeatherState.SNOWING,
			data.weatherTicksRemaining(),
			data.blizzardManual(),
			data.blizzardPhase(),
			data.blizzardIntensity(),
			data.blizzardPhaseTicksRemaining(),
			data.nextNaturalBlizzardTicks(),
			data.blizzardWindAngleRadians(),
			WinterAtmosphere.snowDensity(progress, data.blizzardIntensity()),
			WinterAtmosphere.accumulationMultiplier(progress, data.blizzardIntensity()),
			WinterAtmosphere.depthCap(progress, data.blizzardIntensity()),
			WinterWeatherController.isConstantSnow(data, progress)
		);
	}

	public static void setProgress(MinecraftServer server, double progress) {
		WinterSavedData data = getData(server);
		long totalTicks = WinterConfig.totalDurationTicks();
		double clamped = Math.clamp(progress, 0.0, 1.0);
		data.setActiveTicks(Math.round(clamped * totalTicks), totalTicks);
		reconcileAfterAdministrativeChange(server, data);
	}

	public static void setStage(MinecraftServer server, int stageIndex) {
		setProgress(server, WinterStage.byIndex(stageIndex).startProgress());
	}

	public static void addMinutes(MinecraftServer server, double minutes) {
		WinterSavedData data = getData(server);
		long deltaTicks;
		double ticks = minutes * 60.0 * 20.0;
		if (ticks >= Long.MAX_VALUE) {
			deltaTicks = Long.MAX_VALUE;
		} else if (ticks <= Long.MIN_VALUE) {
			deltaTicks = Long.MIN_VALUE;
		} else {
			deltaTicks = Math.round(ticks);
		}
		data.addActiveTicks(deltaTicks, WinterConfig.totalDurationTicks());
		reconcileAfterAdministrativeChange(server, data);
	}

	public static void setPaused(MinecraftServer server, boolean paused) {
		WinterSavedData data = getData(server);
		data.setAdministrativelyPaused(paused);
		saveAndSync(server, data);
	}

	public static void reset(MinecraftServer server) {
		WinterSavedData data = getData(server);
		WinterWeatherController.reset(server, data);
		saveAndSync(server, data);
	}

	public static boolean startBlizzard(MinecraftServer server, int peakTicks) {
		WinterSavedData data = getData(server);
		if (data.blizzardActive()) {
			return false;
		}
		WinterBlizzardController.start(data, true, Math.max(1, peakTicks));
		WinterWeatherController.beforeLevelTicks(server, data, data.progress(WinterConfig.totalDurationTicks()));
		saveAndSync(server, data);
		return true;
	}

	public static void stopBlizzard(MinecraftServer server, boolean immediate) {
		WinterSavedData data = getData(server);
		int stage = WinterStage.fromProgress(data.progress(WinterConfig.totalDurationTicks())).index();
		WinterBlizzardController.stop(data, immediate, stage);
		WinterWeatherController.beforeLevelTicks(server, data, data.progress(WinterConfig.totalDurationTicks()));
		saveAndSync(server, data);
	}

	public static void setAccumulationPaused(MinecraftServer server, boolean paused) {
		WinterSavedData data = getData(server);
		data.setAccumulationPaused(paused);
		saveAndSync(server, data);
	}

	public static void syncAll(MinecraftServer server) {
		WinterNetwork.sendToAll(server, getData(server), shouldAdvance(server, getData(server)));
	}

	private static void onServerTickPre(TickEvent.ServerTickEvent.Pre event) {
		MinecraftServer server = event.server();
		WinterSavedData data = getData(server);
		boolean initialized = WinterWeatherController.initializeIfNeeded(server, data);
		double progress = data.progress(WinterConfig.totalDurationTicks());
		boolean weatherChanged = WinterWeatherController.beforeLevelTicks(server, data, progress);
		if (initialized || weatherChanged) {
			saveAndSync(server, data);
		}
	}

	private static void onServerTickPost(TickEvent.ServerTickEvent.Post event) {
		MinecraftServer server = event.server();
		WinterSavedData data = getData(server);
		long totalTicks = WinterConfig.totalDurationTicks();
		double previousProgress = data.progress(totalTicks);
		WinterStage previousStage = WinterStage.fromProgress(previousProgress);
		boolean advancing = shouldAdvance(server, data);

		if (advancing && data.activeTicks() < totalTicks) {
			data.addActiveTicks(1L, totalTicks);
		}

		double progress = data.progress(totalTicks);
		boolean blizzardChanged = WinterBlizzardController.tick(data, progress, advancing);
		boolean weatherChanged = WinterWeatherController.tickSchedule(server, data, progress, advancing);
		SnowAccumulationManager.tick(server, data);
		boolean stageChanged = previousStage != WinterStage.fromProgress(progress);
		boolean periodicSync = server.getTickCount() % PERIODIC_SYNC_INTERVAL == 0;

		if (blizzardChanged || weatherChanged || stageChanged || periodicSync) {
			WinterNetwork.sendToAll(server, data, advancing);
		}
	}

	private static boolean shouldAdvance(MinecraftServer server, WinterSavedData data) {
		if (data.administrativelyPaused()) {
			return false;
		}
		if (!WinterConfig.PAUSE_WITHOUT_PLAYERS.get()) {
			return true;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!player.isSpectator() && !isLikelyFakePlayer(player)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isLikelyFakePlayer(ServerPlayer player) {
		String className = player.getClass().getName().toLowerCase(java.util.Locale.ROOT);
		return className.contains("fakeplayer") || className.contains("fake_player");
	}

	private static void syncIfServerPlayer(net.minecraft.world.entity.player.Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			MinecraftServer server = serverPlayer.level().getServer();
			if (server != null) {
				WinterSavedData data = getData(server);
				WinterNetwork.sendToPlayer(serverPlayer, data, shouldAdvance(server, data));
			}
		}
	}

	private static void reconcileAfterAdministrativeChange(MinecraftServer server, WinterSavedData data) {
		double progress = data.progress(WinterConfig.totalDurationTicks());
		WinterBlizzardController.reconcileStage(data, WinterStage.fromProgress(progress).index());
		WinterWeatherController.beforeLevelTicks(server, data, progress);
		saveAndSync(server, data);
	}

	private static void saveAndSync(MinecraftServer server, WinterSavedData data) {
		data.setDirty();
		server.overworld().getDataStorage().scheduleSave();
		WinterNetwork.sendToAll(server, data, shouldAdvance(server, data));
	}

	public record Status(
		long activeTicks,
		long totalTicks,
		double progress,
		WinterStage stage,
		boolean administrativelyPaused,
		boolean advancing,
		boolean snowing,
		int weatherTicksRemaining,
		boolean blizzardManual,
		BlizzardPhase blizzardPhase,
		double blizzardIntensity,
		int blizzardPhaseTicksRemaining,
		int nextNaturalBlizzardTicks,
		float windAngleRadians,
		double snowDensity,
		double accumulationMultiplier,
		int depthCap,
		boolean constantSnow
	) {
	}
}
