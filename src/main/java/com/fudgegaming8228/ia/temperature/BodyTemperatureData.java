package com.fudgegaming8228.ia.temperature;

import com.fudgegaming8228.ia.config.BodyTemperatureConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.capabilities.AutoRegisterCapability;

@AutoRegisterCapability
public final class BodyTemperatureData {
	public static final int CURRENT_DATA_VERSION = 1;

	private double temperatureF = 98.0;
	private double damageAccumulator;
	private double localTargetF = 98.0;
	private double signedRateFPerSecond;
	private double outdoorTargetF = 98.0;
	private double outdoorExposure;
	private double shelterFactor;
	private double shelterBonusF;
	private double ambientTargetF = 98.0;
	private double baseCoolingRate;
	private double weatherMultiplier = 1.0;
	private double armorWarmthDivisor = 1.0;
	private double effectiveCoolingRate;
	private double combinedHeatTargetBonus;
	private double combinedHeatWarmingBonus;
	private double winterSeverity;
	private boolean snowing;
	private boolean powderSnow;
	private boolean frozenHearts;
	private HeatSourceType strongestHeatSource;
	private long lastTemperatureUpdateTick = Long.MIN_VALUE;
	private long lastHeatScanTick = Long.MIN_VALUE;
	private long lastSyncTick = Long.MIN_VALUE;
	private double lastSyncedTemperatureF = Double.NaN;
	private byte lastSyncedStatus = -1;
	private boolean lastSyncedPowderSnow;
	private boolean lastSyncedFrozenHearts;
	private boolean lastSyncedDamageActive;
	private boolean lastSyncedSevere;

	public BodyTemperatureData() {
		this.temperatureF = BodyTemperatureConfig.normalTemperature();
		this.localTargetF = this.temperatureF;
		this.outdoorTargetF = this.temperatureF;
		this.ambientTargetF = this.temperatureF;
	}

	public CompoundTag save() {
		CompoundTag tag = new CompoundTag();
		tag.putInt("data_version", CURRENT_DATA_VERSION);
		tag.putDouble("temperature_f", this.temperatureF);
		tag.putDouble("hypothermia_damage_accumulator", this.damageAccumulator);
		return tag;
	}

	public void load(CompoundTag tag) {
		double loadedTemperature = tag.getDouble("temperature_f").orElse(BodyTemperatureConfig.normalTemperature());
		double loadedAccumulator = tag.getDouble("hypothermia_damage_accumulator").orElse(0.0);
		this.temperatureF = sanitizeTemperature(loadedTemperature);
		this.damageAccumulator = Double.isFinite(loadedAccumulator) ? Math.max(0.0, loadedAccumulator) : 0.0;
		this.frozenHearts = this.temperatureF <= BodyTemperatureConfig.frozenHeartThreshold();
	}

	public void copyPersistentFrom(BodyTemperatureData other) {
		this.temperatureF = sanitizeTemperature(other.temperatureF);
		this.damageAccumulator = Math.max(0.0, other.damageAccumulator);
		this.frozenHearts = other.frozenHearts;
	}

	public void reset() {
		this.temperatureF = BodyTemperatureConfig.normalTemperature();
		this.damageAccumulator = 0.0;
		this.frozenHearts = false;
		this.signedRateFPerSecond = 0.0;
		this.localTargetF = this.temperatureF;
	}

	public void setTemperatureF(double value) {
		this.temperatureF = sanitizeTemperature(value);
		if (this.temperatureF > BodyTemperatureConfig.damageThreshold()) {
			this.damageAccumulator = 0.0;
		}
		updateFrozenState();
	}

	public void setSimulatedTemperatureF(double value) {
		this.temperatureF = sanitizeTemperature(value);
		updateFrozenState();
	}

	public void updateFrozenState() {
		if (this.frozenHearts) {
			if (this.temperatureF > BodyTemperatureConfig.frozenHeartExitThreshold()) {
				this.frozenHearts = false;
			}
		} else if (this.temperatureF <= BodyTemperatureConfig.frozenHeartThreshold()) {
			this.frozenHearts = true;
		}
	}

	private static double sanitizeTemperature(double value) {
		return BodyTemperatureCalculator.clamp(
			value,
			BodyTemperatureConfig.minimumTemperature(),
			BodyTemperatureConfig.maximumStoredTemperature()
		);
	}

	public double temperatureF() { return this.temperatureF; }
	public double damageAccumulator() { return this.damageAccumulator; }
	public void setDamageAccumulator(double value) { this.damageAccumulator = Math.max(0.0, value); }
	public double localTargetF() { return this.localTargetF; }
	public double signedRateFPerSecond() { return this.signedRateFPerSecond; }
	public double outdoorTargetF() { return this.outdoorTargetF; }
	public double outdoorExposure() { return this.outdoorExposure; }
	public double shelterFactor() { return this.shelterFactor; }
	public double shelterBonusF() { return this.shelterBonusF; }
	public double ambientTargetF() { return this.ambientTargetF; }
	public double baseCoolingRate() { return this.baseCoolingRate; }
	public double weatherMultiplier() { return this.weatherMultiplier; }
	public double armorWarmthDivisor() { return this.armorWarmthDivisor; }
	public double effectiveCoolingRate() { return this.effectiveCoolingRate; }
	public double combinedHeatTargetBonus() { return this.combinedHeatTargetBonus; }
	public double combinedHeatWarmingBonus() { return this.combinedHeatWarmingBonus; }
	public double winterSeverity() { return this.winterSeverity; }
	public boolean snowing() { return this.snowing; }
	public boolean powderSnow() { return this.powderSnow; }
	public boolean frozenHearts() { return this.frozenHearts; }
	public HeatSourceType strongestHeatSource() { return this.strongestHeatSource; }
	public long lastTemperatureUpdateTick() { return this.lastTemperatureUpdateTick; }
	public long lastHeatScanTick() { return this.lastHeatScanTick; }
	public long lastSyncTick() { return this.lastSyncTick; }
	public double lastSyncedTemperatureF() { return this.lastSyncedTemperatureF; }
	public byte lastSyncedStatus() { return this.lastSyncedStatus; }
	public boolean lastSyncedPowderSnow() { return this.lastSyncedPowderSnow; }
	public boolean lastSyncedFrozenHearts() { return this.lastSyncedFrozenHearts; }
	public boolean lastSyncedDamageActive() { return this.lastSyncedDamageActive; }
	public boolean lastSyncedSevere() { return this.lastSyncedSevere; }

	public void setEnvironment(
		double localTargetF,
		double signedRate,
		double outdoorTargetF,
		double exposure,
		double shelterFactor,
		double shelterBonusF,
		double ambientTargetF,
		double baseCoolingRate,
		double weatherMultiplier,
		double armorDivisor,
		double effectiveCoolingRate,
		double heatTarget,
		double heatWarming,
		double winterSeverity,
		boolean snowing,
		boolean powderSnow
	) {
		this.localTargetF = localTargetF;
		this.signedRateFPerSecond = signedRate;
		this.outdoorTargetF = outdoorTargetF;
		this.outdoorExposure = exposure;
		this.shelterFactor = shelterFactor;
		this.shelterBonusF = shelterBonusF;
		this.ambientTargetF = ambientTargetF;
		this.baseCoolingRate = baseCoolingRate;
		this.weatherMultiplier = weatherMultiplier;
		this.armorWarmthDivisor = armorDivisor;
		this.effectiveCoolingRate = effectiveCoolingRate;
		this.combinedHeatTargetBonus = heatTarget;
		this.combinedHeatWarmingBonus = heatWarming;
		this.winterSeverity = winterSeverity;
		this.snowing = snowing;
		this.powderSnow = powderSnow;
	}

	public void setHeatResult(HeatSourceScanner.Result result, long tick) {
		this.strongestHeatSource = result.strongestType();
		this.combinedHeatTargetBonus = result.targetBonusF();
		this.combinedHeatWarmingBonus = result.warmingBonusPerSecond();
		this.lastHeatScanTick = tick;
	}

	public void setLastTemperatureUpdateTick(long tick) { this.lastTemperatureUpdateTick = tick; }

	public void markSynced(long tick, byte status, boolean damageActive, boolean severe) {
		this.lastSyncTick = tick;
		this.lastSyncedTemperatureF = this.temperatureF;
		this.lastSyncedStatus = status;
		this.lastSyncedPowderSnow = this.powderSnow;
		this.lastSyncedFrozenHearts = this.frozenHearts;
		this.lastSyncedDamageActive = damageActive;
		this.lastSyncedSevere = severe;
	}
}
