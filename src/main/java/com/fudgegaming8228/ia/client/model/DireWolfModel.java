package com.fudgegaming8228.ia.client.model;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.entity.DireWolf;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import net.minecraft.resources.Identifier;

public final class DireWolfModel extends GeoModel<DireWolf> {
	private static final Identifier MODEL = Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "dire_wolf");
	private static final Identifier ANIMATIONS = Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "dire_wolf");
	private static final Identifier TEXTURE =
		Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "textures/entity/dire_wolf.png");

	@Override
	public Identifier getModelResource(GeoRenderState renderState) {
		return MODEL;
	}

	@Override
	public Identifier getTextureResource(GeoRenderState renderState) {
		return TEXTURE;
	}

	@Override
	public Identifier getAnimationResource(DireWolf animatable) {
		return ANIMATIONS;
	}
}
