package com.fudgegaming8228.ia.insulation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

public record InsulationData(int version, Identifier typeId, int count) {
	public static final int CURRENT_VERSION = 1;

	public static final Codec<InsulationData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.INT.optionalFieldOf("version", CURRENT_VERSION).forGetter(InsulationData::version),
		Identifier.CODEC.fieldOf("type").forGetter(InsulationData::typeId),
		Codec.INT.fieldOf("count").forGetter(InsulationData::count)
	).apply(instance, InsulationData::new));

	public static final StreamCodec<ByteBuf, InsulationData> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT,
		InsulationData::version,
		Identifier.STREAM_CODEC,
		InsulationData::typeId,
		ByteBufCodecs.VAR_INT,
		InsulationData::count,
		InsulationData::new
	);

	public static InsulationData of(InsulationType type, int count) {
		return new InsulationData(CURRENT_VERSION, type.id(), count);
	}
}
