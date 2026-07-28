package com.fudgegaming8228.ia.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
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
				int lightCoords = LightCoordsUtil.getLightCoords(level, mutablePos.set(x, lightSampleY, z));
				long ticks = level.getGameTime();
				float time = (ticks & 131071L) + partialTicks;
				float u = (float)(random.nextDouble() + time * 0.01F * random.nextGaussian());
				float v = (float)(random.nextDouble() + time * 0.001F * random.nextGaussian());
				float vOffset = -((ticks & 511L) + partialTicks) / 512.0F;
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
}
