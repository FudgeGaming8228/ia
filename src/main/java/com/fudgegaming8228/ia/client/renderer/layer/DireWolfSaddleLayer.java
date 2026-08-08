package com.fudgegaming8228.ia.client.renderer.layer;

import com.geckolib.animatable.GeoAnimatable;
import com.fudgegaming8228.ia.entity.DireWolf;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.GeoRenderer;
import com.geckolib.renderer.layer.builtin.BlockAndItemGeoLayer;
import com.geckolib.util.RenderUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Temporary, asset-free saddle visualization. It renders the equipped vanilla
 * saddle item against the existing body bone until a fitted model is supplied.
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public final class DireWolfSaddleLayer extends BlockAndItemGeoLayer {
	private static final String SADDLE_BONE = "body";
	private static final ItemDisplayContext DISPLAY_CONTEXT = ItemDisplayContext.FIXED;

	public DireWolfSaddleLayer(
		EntityRendererProvider.Context context,
		GeoRenderer renderer
	) {
		super(context, renderer);
	}

	@Override
	protected List<RenderData> getRelevantBones(
		GeoAnimatable animatable,
		@Nullable Object relatedObject,
		GeoRenderState renderState,
		float partialTick
	) {
		DireWolf wolf = (DireWolf)animatable;
		if (!wolf.isSaddled()) {
			return List.of();
		}
		ItemStack saddle = wolf.getItemBySlot(EquipmentSlot.SADDLE);
		return List.of(RenderData.item(
			SADDLE_BONE,
			DISPLAY_CONTEXT,
			RenderUtil.createRenderStateForItem(saddle, this.itemModelResolver, DISPLAY_CONTEXT, wolf)
		));
	}

	@Override
	public void addRenderData(
		GeoAnimatable animatable,
		@Nullable Object relatedObject,
		GeoRenderState renderState,
		float partialTick
	) {
		List<RenderData> contents = this.getRelevantBones(animatable, relatedObject, renderState, partialTick);
		if (!contents.isEmpty()) {
			renderState.addGeckolibData(CONTENTS, contents);
		}
	}

	@Override
	protected void submitItemStackRender(
		PoseStack poseStack,
		GeoBone bone,
		ItemStackRenderState stackState,
		ItemDisplayContext displayContext,
		GeoRenderState renderState,
		SubmitNodeCollector renderTasks,
		int packedLight
	) {
		poseStack.pushPose();
		poseStack.translate(0.0, 0.08, -0.08);
		poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
		poseStack.scale(0.72F, 0.72F, 0.72F);
		super.submitItemStackRender(
			poseStack,
			bone,
			stackState,
			displayContext,
			renderState,
			renderTasks,
			packedLight
		);
		poseStack.popPose();
	}
}
