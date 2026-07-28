package com.fudgegaming8228.ia.client.renderer;

import com.fudgegaming8228.ia.client.model.DireWolfModel;
import com.fudgegaming8228.ia.entity.DireWolf;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

public final class DireWolfRenderer extends GeoEntityRenderer<DireWolf, DireWolfRenderState> {
	public DireWolfRenderer(EntityRendererProvider.Context context) {
		super(context, new DireWolfModel());
		this.shadowRadius = 0.7F;
	}

	@Override
	public DireWolfRenderState createRenderState(DireWolf wolf, @Nullable Void relatedObject) {
		return new DireWolfRenderState();
	}

	@Override
	public void extractRenderState(DireWolf wolf, DireWolfRenderState renderState, float partialTick) {
		super.extractRenderState(wolf, renderState, partialTick);
		renderState.laying = wolf.isLaying();
		renderState.acting = wolf.isActing();
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<DireWolfRenderState> renderPassInfo, BoneSnapshots snapshots) {
		DireWolfRenderState state = renderPassInfo.renderState();
		if (state.laying || state.acting || state.deathTime > 0) {
			return;
		}

		snapshots.get("head").ifPresent(head -> {
			float pitch = Mth.clamp(state.xRot, -45.0F, 45.0F) * Mth.DEG_TO_RAD;
			float yaw = Mth.clamp(state.yRot, -60.0F, 60.0F) * Mth.DEG_TO_RAD;
			head.setRotX(head.getRotX() - pitch);
			head.setRotY(head.getRotY() - yaw);
		});
	}
}
