package com.fudgegaming8228.ia.temperature;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.command.BodyTemperatureCommands;
import com.fudgegaming8228.ia.config.BodyTemperatureConfig;
import com.fudgegaming8228.ia.config.WinterConfig;
import com.fudgegaming8228.ia.network.BodyTemperatureNetwork;
import com.fudgegaming8228.ia.network.BodyTemperatureSyncPayload;
import com.fudgegaming8228.ia.winter.WinterEnvironment;
import com.fudgegaming8228.ia.winter.WinterAtmosphere;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

public final class BodyTemperatureManager {
	private static final Identifier CAPABILITY_ID =
		Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "body_temperature");
	private static final int PERIODIC_CORRECTION_TICKS = 100;

	private BodyTemperatureManager() {
	}

	public static void init() {
		AttachCapabilitiesEvent.Entities.BUS.addListener(BodyTemperatureManager::attachCapabilities);
		TickEvent.PlayerTickEvent.Post.BUS.addListener(BodyTemperatureManager::onPlayerTick);
		PlayerEvent.Clone.BUS.addListener(BodyTemperatureManager::onClone);
		PlayerEvent.PlayerLoggedInEvent.BUS.addListener(event -> syncIfServerPlayer(event.getEntity()));
		PlayerEvent.PlayerRespawnEvent.BUS.addListener(event -> syncIfServerPlayer(event.getEntity()));
		PlayerEvent.PlayerChangedDimensionEvent.BUS.addListener(event -> syncIfServerPlayer(event.getEntity()));
		LivingAttackEvent.BUS.addListener(
			(Predicate<LivingAttackEvent>)BodyTemperatureManager::cancelVanillaPlayerFreezeDamage
		);
		BodyTemperatureCommands.init();
	}

	private static void attachCapabilities(AttachCapabilitiesEvent.Entities event) {
		if (event.getObject() instanceof Player) {
			BodyTemperatureProvider provider = new BodyTemperatureProvider();
			event.addCapability(CAPABILITY_ID, provider);
			event.addListener(provider::invalidate);
		}
	}

	private static void onClone(PlayerEvent.Clone event) {
		if (!(event.getEntity() instanceof ServerPlayer replacement)) {
			return;
		}
		BodyTemperatureData replacementData = BodyTemperatureApi.get(replacement);
		if (!event.isWasDeath() || !BodyTemperatureConfig.RESET_TEMPERATURE_ON_DEATH.get()) {
			event.getOriginal().getCapability(BodyTemperatureCapabilities.BODY_TEMPERATURE)
				.ifPresent(replacementData::copyPersistentFrom);
		} else {
			replacementData.reset();
		}
	}

	private static void onPlayerTick(TickEvent.PlayerTickEvent.Post event) {
		if (!(event.player() instanceof ServerPlayer player)
			|| !(player.level() instanceof ServerLevel level)
			|| !player.isAlive()) {
			return;
		}

		BodyTemperatureData data = BodyTemperatureApi.get(player);
		long tick = level.getGameTime();
		boolean spectator = player.isSpectator();
		boolean creativeProtected = player.isCreative() && !BodyTemperatureConfig.AFFECT_CREATIVE_PLAYERS.get();

		if (!spectator && shouldRun(tick, data.lastHeatScanTick(), BodyTemperatureConfig.HEAT_SCAN_INTERVAL_TICKS.get())) {
			data.setHeatResult(HeatSourceScanner.scan(level, player), tick);
		}

		if (!spectator && shouldRun(
			tick,
			data.lastTemperatureUpdateTick(),
			BodyTemperatureConfig.TEMPERATURE_UPDATE_INTERVAL_TICKS.get()
		)) {
			updateTemperature(level, player, data, tick, creativeProtected);
		}

		tickHypothermia(level, player, data, spectator || creativeProtected);
		synchronizeIfNeeded(player, data, tick);
	}

	private static void updateTemperature(
		ServerLevel level,
		ServerPlayer player,
		BodyTemperatureData data,
		long tick,
		boolean creativeProtected
	) {
		long previousTick = data.lastTemperatureUpdateTick();
		int configuredInterval = BodyTemperatureConfig.TEMPERATURE_UPDATE_INTERVAL_TICKS.get();
		long elapsedTicks = previousTick == Long.MIN_VALUE
			? configuredInterval
			: Math.clamp(tick - previousTick, 1L, 40L);
		double elapsedSeconds = elapsedTicks / 20.0;
		data.setLastTemperatureUpdateTick(tick);

		boolean affectedDimension = WinterConfig.affects(level.dimension());
		double severity = affectedDimension && !creativeProtected
			? WinterEnvironment.globalProgress(level.getServer())
			: 0.0;
		boolean snowing = affectedDimension && !creativeProtected && WinterEnvironment.isSnowing(level.getServer());
		BlockPos samplePosition = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
		double exposure = WinterEnvironment.outdoorExposure(level, samplePosition);
		double shelterFactor = 1.0 - exposure;
		double normal = BodyTemperatureConfig.normalTemperature();
		double minimum = BodyTemperatureConfig.minimumTemperature();
		double normalOutdoorTarget = BodyTemperatureCalculator.outdoorTarget(
			severity,
			normal,
			BodyTemperatureConfig.FINAL_OUTDOOR_TARGET_F.get(),
			BodyTemperatureConfig.OUTDOOR_TARGET_EXPONENT.get()
		);
		double blizzardIntensity = affectedDimension && !creativeProtected
			? WinterEnvironment.blizzardIntensity(level.getServer())
			: 0.0;
		double outdoorTarget = WinterAtmosphere.blizzardAdjustedOutdoorTarget(
			normalOutdoorTarget,
			blizzardIntensity
		);
		double shelterBonus = BodyTemperatureCalculator.shelterTargetBonus(
			exposure,
			BodyTemperatureConfig.FULL_SHELTER_TARGET_BONUS_F.get()
		);
		double ambientTarget = Math.min(normal, outdoorTarget + shelterBonus);
		double baseCooling = BodyTemperatureCalculator.baseOutdoorCooling(
			severity,
			BodyTemperatureConfig.MAXIMUM_OUTDOOR_COOLING_PER_SECOND.get(),
			BodyTemperatureConfig.OUTDOOR_COOLING_EXPONENT.get()
		);
		double shelterCooling = BodyTemperatureCalculator.shelterCoolingMultiplier(
			exposure,
			BodyTemperatureConfig.FULL_SHELTER_COOLING_MULTIPLIER.get()
		);
		double weatherMultiplier = WinterAtmosphere.weatherCoolingMultiplier(
			snowing,
			exposure,
			BodyTemperatureConfig.SNOWFALL_COOLING_MULTIPLIER.get(),
			blizzardIntensity
		);
		double armorDivisor = Math.max(1.0, ArmorWarmthCalculator.divisor(player));
		double effectiveCooling = baseCooling * shelterCooling * weatherMultiplier / armorDivisor;
		double heatTarget = data.combinedHeatTargetBonus();
		double heatWarming = data.combinedHeatWarmingBonus();
		double localTarget = BodyTemperatureCalculator.clamp(ambientTarget + heatTarget, minimum, normal);
		double passiveWarming = BodyTemperatureCalculator.passiveWarmingRate(
			exposure,
			BodyTemperatureConfig.PASSIVE_OUTDOOR_WARMING_PER_SECOND.get(),
			BodyTemperatureConfig.PASSIVE_INDOOR_WARMING_PER_SECOND.get()
		);
		double effectiveWarming = passiveWarming + heatWarming;
		boolean powderSnow = isMeaningfullyInsidePowderSnow(level, player);

		if (powderSnow && !creativeProtected) {
			localTarget = BodyTemperatureCalculator.powderSnowTarget(
				localTarget,
				BodyTemperatureConfig.POWDER_SNOW_TARGET_F.get()
			);
			effectiveCooling = BodyTemperatureCalculator.powderSnowCooling(
				effectiveCooling,
				BodyTemperatureConfig.POWDER_SNOW_COOLING_PER_SECOND.get(),
				armorDivisor
			);
		}
		if (data.temperatureF() > normal && effectiveCooling <= 0.0) {
			effectiveCooling = passiveWarming;
		}

		double signedRate = data.temperatureF() > localTarget
			? -effectiveCooling
			: data.temperatureF() < localTarget ? effectiveWarming : 0.0;
		double nextTemperature = BodyTemperatureCalculator.moveToward(
			data.temperatureF(),
			localTarget,
			Math.abs(signedRate),
			elapsedSeconds
		);
		data.setEnvironment(
			localTarget,
			signedRate,
			outdoorTarget,
			exposure,
			shelterFactor,
			shelterBonus,
			ambientTarget,
			baseCooling,
			weatherMultiplier,
			armorDivisor,
			effectiveCooling,
			heatTarget,
			heatWarming,
			severity,
			snowing,
			powderSnow
		);
		data.setSimulatedTemperatureF(nextTemperature);
	}

	private static void tickHypothermia(
		ServerLevel level,
		ServerPlayer player,
		BodyTemperatureData data,
		boolean damageProtected
	) {
		double threshold = BodyTemperatureConfig.damageThreshold();
		if (damageProtected || data.temperatureF() > threshold) {
			data.setDamageAccumulator(Math.max(0.0, data.damageAccumulator() - 4.0));
			return;
		}

		double multiplier = BodyTemperatureCalculator.damageRateMultiplier(
			data.temperatureF(),
			threshold,
			BodyTemperatureConfig.ZERO_DEGREE_RATE_MULTIPLIER.get(),
			BodyTemperatureConfig.NEGATIVE_TEN_DEGREE_STEP_MULTIPLIER.get()
		);
		double accumulator = data.damageAccumulator() + multiplier;
		double interval = BodyTemperatureConfig.BASE_DAMAGE_INTERVAL_TICKS_AT_10F.get();
		while (accumulator >= interval && player.isAlive()) {
			player.hurtServer(
				level,
				BodyTemperatureDamage.source(level),
				BodyTemperatureConfig.HYPOTHERMIA_DAMAGE_AMOUNT.get().floatValue()
			);
			accumulator -= interval;
		}
		data.setDamageAccumulator(accumulator);
	}

	private static boolean cancelVanillaPlayerFreezeDamage(LivingAttackEvent event) {
		return event.getEntity() instanceof Player && event.getSource().is(DamageTypes.FREEZE);
	}

	private static boolean isMeaningfullyInsidePowderSnow(ServerLevel level, Player player) {
		AABB box = player.getBoundingBox().deflate(0.002);
		int minX = Mth.floor(box.minX);
		int minY = Mth.floor(box.minY);
		int minZ = Mth.floor(box.minZ);
		int maxX = Mth.floor(box.maxX - 1.0E-7);
		int maxY = Mth.floor(box.maxY - 1.0E-7);
		int maxZ = Mth.floor(box.maxZ - 1.0E-7);
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				for (int z = minZ; z <= maxZ; z++) {
					cursor.set(x, y, z);
					if (level.hasChunkAt(cursor) && level.getBlockState(cursor).is(Blocks.POWDER_SNOW)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static void synchronizeIfNeeded(ServerPlayer player, BodyTemperatureData data, long tick) {
		byte status = BodyTemperatureSyncPayload.trend(data.signedRateFPerSecond());
		boolean damageActive = data.temperatureF() <= BodyTemperatureConfig.damageThreshold();
		boolean severe = data.temperatureF() <= 0.0;
		boolean first = data.lastSyncTick() == Long.MIN_VALUE;
		long elapsed = first ? Long.MAX_VALUE : tick - data.lastSyncTick();
		boolean meaningfulState = first
			|| status != data.lastSyncedStatus()
			|| data.powderSnow() != data.lastSyncedPowderSnow()
			|| data.frozenHearts() != data.lastSyncedFrozenHearts()
			|| damageActive != data.lastSyncedDamageActive()
			|| severe != data.lastSyncedSevere();
		boolean ordinary = elapsed >= BodyTemperatureConfig.ORDINARY_SYNC_INTERVAL_TICKS.get()
			&& (Double.isNaN(data.lastSyncedTemperatureF())
				|| Math.abs(data.temperatureF() - data.lastSyncedTemperatureF())
					>= BodyTemperatureConfig.SYNC_TEMPERATURE_DIFFERENCE_F.get());
		boolean correction = elapsed >= PERIODIC_CORRECTION_TICKS;
		if (meaningfulState || ordinary || correction) {
			syncNow(player, data);
		}
	}

	public static void syncNow(ServerPlayer player, BodyTemperatureData data) {
		BodyTemperatureNetwork.sendToPlayer(player, data);
		long tick = player.level().getGameTime();
		data.markSynced(
			tick,
			BodyTemperatureSyncPayload.trend(data.signedRateFPerSecond()),
			data.temperatureF() <= BodyTemperatureConfig.damageThreshold(),
			data.temperatureF() <= 0.0
		);
	}

	private static void syncIfServerPlayer(Player player) {
		if (player instanceof ServerPlayer serverPlayer) {
			syncNow(serverPlayer, BodyTemperatureApi.get(serverPlayer));
		}
	}

	private static boolean shouldRun(long tick, long previousTick, int interval) {
		return previousTick == Long.MIN_VALUE || tick - previousTick >= Math.max(1, interval);
	}
}
