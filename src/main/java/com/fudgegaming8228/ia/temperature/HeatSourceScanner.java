package com.fudgegaming8228.ia.temperature;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.config.BodyTemperatureConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class HeatSourceScanner {
	private static final TagKey<Block> TORCHES = tag("torches");
	private static final TagKey<Block> FURNACES = tag("furnaces");
	private static final TagKey<Block> FIRES = tag("fires");
	private static final TagKey<Block> CAMPFIRES = tag("campfires");
	private static final int MAX_SCAN_RADIUS = 6;

	private HeatSourceScanner() {
	}

	public static Result scan(ServerLevel level, Player player) {
		Vec3 playerCenter = player.getBoundingBox().getCenter();
		BlockPos center = BlockPos.containing(playerCenter);
		double totalTarget = 0.0;
		double totalWarming = 0.0;
		double strongestTarget = 0.0;
		double strongestWarming = 0.0;
		HeatSourceType strongestType = null;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

		for (int x = -MAX_SCAN_RADIUS; x <= MAX_SCAN_RADIUS; x++) {
			for (int y = -MAX_SCAN_RADIUS; y <= MAX_SCAN_RADIUS; y++) {
				for (int z = -MAX_SCAN_RADIUS; z <= MAX_SCAN_RADIUS; z++) {
					cursor.set(center.getX() + x, center.getY() + y, center.getZ() + z);
					if (!level.hasChunkAt(cursor)) {
						continue;
					}
					BlockState state = level.getBlockState(cursor);
					HeatSourceType type = classify(state);
					if (type == null) {
						continue;
					}

					Vec3 sourceCenter = Vec3.atCenterOf(cursor);
					double distanceSqr = playerCenter.distanceToSqr(sourceCenter);
					double radius = Math.min(MAX_SCAN_RADIUS, Math.max(0.0, type.radius()));
					if (distanceSqr >= radius * radius || !hasUnblockedPath(level, player, playerCenter, sourceCenter, cursor)) {
						continue;
					}

					double falloff = BodyTemperatureCalculator.smoothFalloff(Math.sqrt(distanceSqr), radius);
					double target = type.targetBonusF() * falloff;
					double warming = type.warmingPerSecond() * falloff;
					totalTarget += target;
					totalWarming += warming;
					if (target > strongestTarget) {
						strongestTarget = target;
						strongestType = type;
					}
					strongestWarming = Math.max(strongestWarming, warming);
				}
			}
		}

		BodyTemperatureCalculator.HeatCombined combined = BodyTemperatureCalculator.combineHeat(
			strongestTarget,
			totalTarget,
			strongestWarming,
			totalWarming,
			BodyTemperatureConfig.SECONDARY_HEAT_CONTRIBUTION_FACTOR.get(),
			BodyTemperatureConfig.MAXIMUM_COMBINED_HEAT_TARGET_BONUS_F.get(),
			BodyTemperatureConfig.MAXIMUM_COMBINED_HEAT_WARMING_PER_SECOND.get()
		);
		return new Result(combined.targetBonus(), combined.warmingBonus(), strongestType);
	}

	private static HeatSourceType classify(BlockState state) {
		if (state.is(TORCHES)) {
			return HeatSourceType.TORCH;
		}
		if (state.is(FIRES)) {
			return HeatSourceType.FIRE;
		}
		if (state.is(FURNACES) && isLit(state)) {
			return HeatSourceType.FURNACE;
		}
		if (state.is(CAMPFIRES) && isLit(state)) {
			return HeatSourceType.CAMPFIRE;
		}
		return null;
	}

	private static boolean isLit(BlockState state) {
		return state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT);
	}

	private static boolean hasUnblockedPath(
		ServerLevel level, Player player, Vec3 start, Vec3 end, BlockPos sourcePosition
	) {
		BlockHitResult hit = level.clip(new ClipContext(
			start,
			end,
			ClipContext.Block.COLLIDER,
			ClipContext.Fluid.NONE,
			player
		));
		return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(sourcePosition);
	}

	private static TagKey<Block> tag(String path) {
		return TagKey.create(
			Registries.BLOCK,
			Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "body_temperature/" + path)
		);
	}

	public record Result(double targetBonusF, double warmingBonusPerSecond, HeatSourceType strongestType) {
		public static final Result NONE = new Result(0.0, 0.0, null);
	}
}
