package com.fudgegaming8228.ia.client.renderer;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.GeoRenderState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public final class DireWolfRenderState extends LivingEntityRenderState implements GeoRenderState {
	private final Map<DataTicket<?>, Object> geckolibData = new HashMap<>();
	public boolean laying;
	public boolean acting;

	@Override
	public Map<DataTicket<?>, Object> getDataMap() {
		return this.geckolibData;
	}
}
