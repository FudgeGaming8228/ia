package com.fudgegaming8228.ia.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

public final class GlobalSnowRenderer extends WeatherEffectRenderer {
	@Override
	public void extractRenderState(
		Level level,
		int ticks,
		float partialTicks,
		Vec3 cameraPos,
		WeatherRenderState renderState
	) {
		if (!(level instanceof ClientLevel clientLevel) || !ClientWinterState.shouldForceGlobalSnow(clientLevel)) {
			super.extractRenderState(level, ticks, partialTicks, cameraPos, renderState);
			return;
		}

		renderState.intensity = ClientWinterState.snowIntensity();
		if (renderState.intensity <= 0.01F) {
			return;
		}

		renderState.radius = Math.clamp(Minecraft.getInstance().options.weatherRadius().get(), 1, 15);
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
				int lightCoords = LevelRenderer.getLightCoords(level, mutablePos.set(x, lightSampleY, z));
				float time = ticks + partialTicks;
				float u = (float)(random.nextDouble() + time * 0.01F * random.nextGaussian());
				float v = (float)(random.nextDouble() + time * 0.001F * random.nextGaussian());
				float vOffset = -((ticks & 511) + partialTicks) / 512.0F;
				int brightenedLight = LightCoordsUtil.pack(
					(LightCoordsUtil.block(lightCoords) * 3 + 15) / 4,
					(LightCoordsUtil.sky(lightCoords) * 3 + 15) / 4
				);
				renderState.snowColumns.add(
					new ColumnInstance(x, z, bottomY, topY, u, vOffset + v, brightenedLight)
				);
			}
		}
	}

	@Override
	public void tickRainParticles(
		ClientLevel level,
		Camera camera,
		int ticks,
		ParticleStatus particleStatus,
		int weatherRadius
	) {
		if (!ClientWinterState.shouldForceGlobalSnow(level)) {
			super.tickRainParticles(level, camera, ticks, particleStatus, weatherRadius);
			return;
		}

		float intensity = ClientWinterState.snowIntensity();
		if (intensity <= 0.02F || particleStatus == ParticleStatus.MINIMAL && ticks % 8 != 0) {
			return;
		}

		RandomSource random = RandomSource.create(ticks * 312987231L);
		BlockPos cameraPosition = camera.blockPosition();
		int radius = Math.clamp(weatherRadius, 2, 12);
		int particleCount = Math.clamp((int)(2 + intensity * intensity * 18), 1, 20);
		if (particleStatus == ParticleStatus.DECREASED) {
			particleCount = Math.max(1, particleCount / 2);
		} else if (particleStatus == ParticleStatus.MINIMAL) {
			particleCount = 1;
		}

		for (int index = 0; index < particleCount; index++) {
			int x = cameraPosition.getX() + random.nextInt(radius * 2 + 1) - radius;
			int z = cameraPosition.getZ() + random.nextInt(radius * 2 + 1) - radius;
			int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
			if (surfaceY > cameraPosition.getY() + 10 || surfaceY < cameraPosition.getY() - 10) {
				continue;
			}

			double particleX = x + random.nextDouble();
			double particleY = Math.max(surfaceY + 0.5, camera.position().y + 3.0 + random.nextDouble() * 7.0);
			double particleZ = z + random.nextDouble();
			level.addParticle(
				ParticleTypes.SNOWFLAKE,
				particleX,
				particleY,
				particleZ,
				(random.nextDouble() - 0.5) * 0.012,
				-0.025 - random.nextDouble() * 0.025,
				(random.nextDouble() - 0.5) * 0.012
			);
		}
	}
}
