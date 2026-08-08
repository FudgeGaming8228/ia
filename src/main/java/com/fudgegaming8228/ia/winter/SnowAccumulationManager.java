package com.fudgegaming8228.ia.winter;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.config.WinterConfig;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

public final class SnowAccumulationManager {
	public static final TagKey<Block> REPLACEABLE = TagKey.create(
		Registries.BLOCK,
		Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "snow_accumulation_replaceable")
	);
	public static final TagKey<Block> PROTECTED_SUPPORT = TagKey.create(
		Registries.BLOCK,
		Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "snow_accumulation_protected")
	);
	private static final RandomSource RANDOM = RandomSource.create();
	private static double attemptBudget;
	private static int playerCursor;
	private static long sampleAttempts;
	private static long samplePlacements;
	private static long sampleUnloaded;
	private static long sampleExposure;
	private static long sampleUnsafe;
	private static long previousAttempts;
	private static long previousPlacements;
	private static long previousUnloaded;
	private static long previousExposure;
	private static long previousUnsafe;

	private SnowAccumulationManager() {
	}

	public static void tick(MinecraftServer server, WinterSavedData data) {
		if (server.getTickCount() % 20 == 0) {
			rotateCounters();
		}
		ServerLevel level = server.overworld();
		double progress = data.progress(WinterConfig.totalDurationTicks());
		boolean snowing = data.weatherState() == WinterWeatherState.SNOWING;
		if (!WinterConfig.ENABLE_SNOW_ACCUMULATION.get()
			|| data.accumulationPaused()
			|| !snowing
			|| !WinterConfig.affects(level.dimension())) {
			attemptBudget = Math.min(attemptBudget, 1.0);
			return;
		}

		List<ServerPlayer> players = level.players().stream()
			.filter(player -> !player.isSpectator() && player.isAlive() && !isLikelyFakePlayer(player))
			.toList();
		if (players.isEmpty()) {
			return;
		}

		double intensity = data.blizzardIntensity();
		double perSecond = WinterAtmosphere.attemptsPerSecondPerPlayer(progress, intensity);
		attemptBudget += perSecond * players.size() / 20.0;
		int ordinaryCap = Math.max(0, WinterConfig.MAXIMUM_ORDINARY_ACCUMULATION_ATTEMPTS_PER_TICK.get());
		int blizzardCap = Math.max(
			ordinaryCap,
			WinterConfig.MAXIMUM_BLIZZARD_ACCUMULATION_ATTEMPTS_PER_TICK.get()
		);
		int cap = (int)Math.round(ordinaryCap + (blizzardCap - ordinaryCap) * intensity);
		attemptBudget = Math.min(attemptBudget, Math.max(1.0, cap * 2.0));
		int attempts = Math.min(cap, (int)Math.floor(attemptBudget));
		attemptBudget -= attempts;

		for (int index = 0; index < attempts; index++) {
			ServerPlayer player = players.get(Math.floorMod(playerCursor++, players.size()));
			sampleAttempts++;
			attempt(level, player, data, progress, intensity);
		}
	}

	public static Status status(MinecraftServer server, WinterSavedData data) {
		double progress = data.progress(WinterConfig.totalDurationTicks());
		double intensity = data.blizzardIntensity();
		return new Status(
			WinterConfig.ENABLE_SNOW_ACCUMULATION.get(),
			data.accumulationPaused(),
			WinterAtmosphere.baseAccumulationMultiplier(progress),
			WinterAtmosphere.accumulationMultiplier(progress, intensity),
			WinterAtmosphere.attemptsPerSecondPerPlayer(progress, intensity),
			intensity > 0.0
				? WinterConfig.MAXIMUM_BLIZZARD_ACCUMULATION_ATTEMPTS_PER_TICK.get()
				: WinterConfig.MAXIMUM_ORDINARY_ACCUMULATION_ATTEMPTS_PER_TICK.get(),
			WinterConfig.ACCUMULATION_RADIUS_CHUNKS.get(),
			WinterAtmosphere.baseDepthCap(progress),
			WinterAtmosphere.depthCap(progress, intensity) - WinterAtmosphere.baseDepthCap(progress),
			previousAttempts,
			previousPlacements,
			previousUnloaded,
			previousExposure,
			previousUnsafe
		);
	}

	private static void attempt(
		ServerLevel level,
		ServerPlayer player,
		WinterSavedData data,
		double progress,
		double intensity
	) {
		int radius = Math.max(0, WinterConfig.ACCUMULATION_RADIUS_CHUNKS.get());
		int chunkX = SectionPos.blockToSectionCoord(player.getBlockX()) + RANDOM.nextIntBetweenInclusive(-radius, radius);
		int chunkZ = SectionPos.blockToSectionCoord(player.getBlockZ()) + RANDOM.nextIntBetweenInclusive(-radius, radius);
		if (!level.getChunkSource().hasChunk(chunkX, chunkZ)) {
			sampleUnloaded++;
			return;
		}

		int x = SectionPos.sectionToBlockCoord(chunkX) + RANDOM.nextInt(16);
		int z = SectionPos.sectionToBlockCoord(chunkZ) + RANDOM.nextInt(16);
		if (intensity > 0.0 && RANDOM.nextDouble() < 0.45 * intensity) {
			Direction wind = windDirection(data.blizzardWindAngleRadians());
			x += wind.getStepX();
			z += wind.getStepZ();
			if (!level.getChunkSource().hasChunk(
				SectionPos.blockToSectionCoord(x),
				SectionPos.blockToSectionCoord(z)
			)) {
				sampleUnloaded++;
				return;
			}
		}

		int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
		BlockPos target = new BlockPos(x, surfaceY, z);
		if (!level.hasChunkAt(target) || !level.canSeeSky(target)) {
			sampleExposure++;
			return;
		}

		int maximumDepth = WinterAtmosphere.depthCap(progress, intensity);
		int localCap = localDepthCap(level.getSeed(), x, z, maximumDepth);
		if (intensity > 0.0) {
			Direction wind = windDirection(data.blizzardWindAngleRadians());
			int upwindX = x - wind.getStepX();
			int upwindZ = z - wind.getStepZ();
			if (level.getChunkSource().hasChunk(
				SectionPos.blockToSectionCoord(upwindX),
				SectionPos.blockToSectionCoord(upwindZ)
			)) {
				int upwindHeight = level.getHeight(Heightmap.Types.MOTION_BLOCKING, upwindX, upwindZ);
				int difference = upwindHeight - surfaceY;
				if (difference >= 1 && difference <= 3) {
					localCap = Math.min(maximumDepth, localCap + 2);
				}
			}
		}

		BlockState targetState = level.getBlockState(target);
		BlockPos topSnow = null;
		if (targetState.is(Blocks.SNOW)) {
			topSnow = target;
		} else if (level.getBlockState(target.below()).is(Blocks.SNOW)) {
			topSnow = target.below();
		}
		int existingDepth = topSnow == null ? 0 : contiguousDepth(level, topSnow, maximumDepth);
		if (existingDepth >= localCap) {
			sampleUnsafe++;
			return;
		}

		if (topSnow != null) {
			BlockPos supportPos = supportBelowSnow(level, topSnow);
			if (level.getBlockState(supportPos).is(PROTECTED_SUPPORT)
				|| level.getBlockEntity(supportPos) != null) {
				sampleUnsafe++;
				return;
			}
			BlockState snow = level.getBlockState(topSnow);
			int layers = snow.getValue(SnowLayerBlock.LAYERS);
			if (layers < SnowLayerBlock.MAX_HEIGHT) {
				place(level, topSnow, snow.setValue(SnowLayerBlock.LAYERS, layers + 1));
			} else {
				BlockPos above = topSnow.above();
				placeNewLayer(level, above, level.getBlockState(above));
			}
			return;
		}

		placeNewLayer(level, target, targetState);
	}

	private static void placeNewLayer(ServerLevel level, BlockPos position, BlockState existing) {
		boolean replaceablePlant = existing.is(REPLACEABLE);
		if (!existing.isAir() && !replaceablePlant) {
			sampleUnsafe++;
			return;
		}
		if (!existing.getFluidState().isEmpty() || level.getBlockEntity(position) != null) {
			sampleUnsafe++;
			return;
		}
		BlockPos supportPos = position.below();
		BlockState support = level.getBlockState(supportPos);
		if (support.is(PROTECTED_SUPPORT)
			|| level.getBlockEntity(supportPos) != null
			|| !support.getFluidState().isEmpty()) {
			sampleUnsafe++;
			return;
		}
		place(level, position, Blocks.SNOW.defaultBlockState());
	}

	private static void place(ServerLevel level, BlockPos position, BlockState state) {
		if (!state.canSurvive(level, position)
			|| !level.getEntities((Entity)null, new AABB(position), Entity::isAlive).isEmpty()) {
			sampleUnsafe++;
			return;
		}
		if (level.setBlock(position, state, Block.UPDATE_NEIGHBORS | Block.UPDATE_CLIENTS)) {
			samplePlacements++;
		} else {
			sampleUnsafe++;
		}
	}

	private static int contiguousDepth(ServerLevel level, BlockPos topSnow, int maximum) {
		int depth = 0;
		BlockPos.MutableBlockPos cursor = topSnow.mutable();
		while (depth < maximum) {
			BlockState state = level.getBlockState(cursor);
			if (!state.is(Blocks.SNOW)) {
				break;
			}
			depth += state.getValue(SnowLayerBlock.LAYERS);
			cursor.move(Direction.DOWN);
		}
		return depth;
	}

	private static BlockPos supportBelowSnow(ServerLevel level, BlockPos topSnow) {
		BlockPos.MutableBlockPos cursor = topSnow.mutable();
		for (int index = 0; index < 3 && level.getBlockState(cursor).is(Blocks.SNOW); index++) {
			cursor.move(Direction.DOWN);
		}
		return cursor.immutable();
	}

	public static int localDepthCap(long seed, int x, int z, int maximumDepth) {
		long hash = seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL;
		hash ^= hash >>> 30;
		hash *= 0xBF58476D1CE4E5B9L;
		hash ^= hash >>> 27;
		hash *= 0x94D049BB133111EBL;
		hash ^= hash >>> 31;
		int variation = (int)Math.floorMod(hash, 4L) - 1;
		return Math.clamp(maximumDepth + variation, 1, Math.max(1, maximumDepth));
	}

	private static Direction windDirection(float angle) {
		double x = Math.cos(angle);
		double z = Math.sin(angle);
		if (Math.abs(x) >= Math.abs(z)) {
			return x >= 0.0 ? Direction.EAST : Direction.WEST;
		}
		return z >= 0.0 ? Direction.SOUTH : Direction.NORTH;
	}

	private static void rotateCounters() {
		previousAttempts = sampleAttempts;
		previousPlacements = samplePlacements;
		previousUnloaded = sampleUnloaded;
		previousExposure = sampleExposure;
		previousUnsafe = sampleUnsafe;
		sampleAttempts = 0;
		samplePlacements = 0;
		sampleUnloaded = 0;
		sampleExposure = 0;
		sampleUnsafe = 0;
	}

	private static boolean isLikelyFakePlayer(ServerPlayer player) {
		String className = player.getClass().getName().toLowerCase(java.util.Locale.ROOT);
		return className.contains("fakeplayer") || className.contains("fake_player");
	}

	public record Status(
		boolean enabled,
		boolean paused,
		double stageMultiplier,
		double effectiveMultiplier,
		double attemptsPerSecond,
		int globalTickCap,
		int radiusChunks,
		int stageDepthCap,
		int blizzardDepthAllowance,
		long attemptsLastSecond,
		long placementsLastSecond,
		long unloadedRejections,
		long exposureRejections,
		long unsafeRejections
	) {
	}
}
