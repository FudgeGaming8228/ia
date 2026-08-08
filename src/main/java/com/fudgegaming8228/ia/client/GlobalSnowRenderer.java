package com.fudgegaming8228.ia.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

public final class GlobalSnowRenderer extends WeatherEffectRenderer {
	@Override
	public void extractRenderState(
		ClientLevel level,
		float partialTicks,
		Vec3 cameraPos,
		WeatherRenderState renderState
	) {
		if (!ClientWinterState.shouldForceGlobalSnow(level)) {
			super.extractRenderState(level, partialTicks, cameraPos, renderState);
			return;
		}

		renderState.intensity = ClientWinterState.snowIntensity();
		if (renderState.intensity <= 0.01F) {
			return;
		}

		int configuredRadius = Math.clamp(Minecraft.getInstance().options.weatherRadius().get(), 1, 15);
		renderState.radius = ClientWinterState.blizzardIntensity() > 0.01F
			? Math.min(configuredRadius, Math.max(3, Mth.ceil(ClientWinterState.blizzardFogEnd() + 2.0F)))
			: configuredRadius;
		float density = Math.clamp(
			ClientWinterState.snowDensity() * particleScale(Minecraft.getInstance().options.particles().get()),
			0.0F,
			8.0F
		);
		float windStrength = ClientWinterState.windStrength();
		float windAngle = ClientWinterState.windAngleRadians();
		int cameraX = Mth.floor(cameraPos.x);
		int cameraY = Mth.floor(cameraPos.y);
		int cameraZ = Mth.floor(cameraPos.z);
		BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
		RandomSource random = RandomSource.createThreadLocalInstance();

		for (int z = cameraZ - renderState.radius; z <= cameraZ + renderState.radius; z++) {
			for (int x = cameraX - renderState.radius; x <= cameraX + renderState.radius; x++) {
				if (!level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) {
					continue;
				}

				// Starting each column at the precipitation-blocking surface lets
				// depth testing keep snowfall above roofs instead of inside them.
				int terrainHeight = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
				int bottomY = Math.max(cameraY - renderState.radius, terrainHeight);
				int topY = Math.max(cameraY + renderState.radius, terrainHeight);
				if (topY <= bottomY) {
					continue;
				}

				int seed = x * x * 3121 + x * 45238971 ^ z * z * 418711 + z * 13761;
				random.setSeed(seed);
				int lightSampleY = Math.max(cameraY, terrainHeight);
				int lightCoords = LightCoordsUtil.getLightCoords(level, mutablePos.set(x, lightSampleY, z));
				long ticks = level.getGameTime();
				float time = (ticks & 131071L) + partialTicks;
				float u = (float)(random.nextDouble() + time * 0.01F * random.nextGaussian());
				float v = (float)(random.nextDouble() + time * 0.001F * random.nextGaussian());
				int brightenedLight = LightCoordsUtil.pack(
					(LightCoordsUtil.block(lightCoords) * 3 + 15) / 4,
					(LightCoordsUtil.sky(lightCoords) * 3 + 15) / 4
				);
				float distance = Mth.sqrt((x - cameraX) * (x - cameraX) + (z - cameraZ) * (z - cameraZ));
				float normalizedDistance = distance / Math.max(1.0F, renderState.radius);
				float lod = normalizedDistance < 0.35F ? 1.0F : normalizedDistance < 0.70F ? 0.65F : 0.35F;
				float desiredPasses = density * lod;
				int passes = Mth.floor(desiredPasses);
				if (random.nextFloat() < desiredPasses - passes) {
					passes++;
				}
				for (int pass = 0; pass < Math.min(8, passes); pass++) {
					random.setSeed(seed * 31L + pass * 0x9E3779B9L);
					float depthFactor = 1.0F - normalizedDistance * 0.55F;
					float gust = Mth.sin((time + seed * 0.01F) * 0.025F) * 0.22F;
					float drift = windStrength * depthFactor * (1.0F + gust);
					float windU = time * 0.0045F * drift * Mth.cos(windAngle);
					float windV = time * 0.0018F * drift * Mth.sin(windAngle);
					float speedVariation = 0.75F + random.nextFloat() * 0.65F;
					float passVOffset = -((ticks & 511L) + partialTicks) / (512.0F / speedVariation);
					renderState.snowColumns.add(
						new ColumnInstance(
							x,
							z,
							bottomY,
							topY,
							u + windU + random.nextFloat(),
							passVOffset + v + windV + random.nextFloat(),
							brightenedLight
						)
					);
				}
			}
		}
	}

	private static float particleScale(ParticleStatus status) {
		return switch (status) {
			case ALL -> 1.0F;
			case DECREASED -> 0.65F;
			case MINIMAL -> 0.35F;
		};
	}
}
