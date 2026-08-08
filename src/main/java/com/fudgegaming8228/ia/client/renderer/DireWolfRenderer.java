package com.fudgegaming8228.ia.client.renderer;

import com.fudgegaming8228.ia.client.model.DireWolfModel;
import com.fudgegaming8228.ia.client.renderer.layer.DireWolfSaddleLayer;
import com.fudgegaming8228.ia.entity.DireWolf;
import com.geckolib.renderer.GeoEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public final class DireWolfRenderer extends GeoEntityRenderer<DireWolf, LivingEntityRenderState> {
	@SuppressWarnings({"rawtypes", "unchecked"})
	public DireWolfRenderer(EntityRendererProvider.Context context) {
		super(context, new DireWolfModel());
		this.shadowRadius = 0.7F;
		this.withRenderLayer(new DireWolfSaddleLayer(context, this));
	}
}
