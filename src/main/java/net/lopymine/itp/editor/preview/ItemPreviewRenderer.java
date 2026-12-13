package net.lopymine.itp.editor.preview;

//? if >=1.21.11 {

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

//? if >=26.2 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
//?} else {
/*import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.lopymine.itp.particle.ItemParticle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.rendertype.*;
import net.minecraft.resources.Identifier;
*///?}

public class ItemPreviewRenderer extends PictureInPictureRenderer<ItemPreviewRenderState> {

	//? if >=26.2 {
	private final QuadParticleRenderState particles = new QuadParticleRenderState();
	//?} else {
	/*private static final Map<Identifier, RenderType> PARTICLE_TYPES = new ConcurrentHashMap<>();

	public ItemPreviewRenderer(MultiBufferSource.BufferSource bufferSource) {
		super(bufferSource);
	}
	*///?}

	@Override
	public Class<ItemPreviewRenderState> getRenderStateClass() {
		return ItemPreviewRenderState.class;
	}

	//? if >=26.2 {
	@Override
	protected void renderToTexture(ItemPreviewRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
		PreviewScene scene = state.scene();
		Minecraft.getInstance().gameRenderer.lighting().setupFor(scene.getItemState().usesBlockLight() ? Lighting.Entry.ITEMS_3D : Lighting.Entry.ITEMS_FLAT);

		poseStack.scale(1.0F, -1.0F, -1.0F);
		poseStack.mulPose(state.view());

		int fullBright = 0xF000F0;
		if (!scene.getItemState().isEmpty()) {
			scene.getItemState().submit(poseStack, collector, fullBright, OverlayTexture.NO_OVERLAY, 0);
		}

		this.particles.clear();
		Matrix4f toPreview = new Matrix4f(poseStack.last().pose());
		Quaternionf billboard = new Quaternionf().rotationX((float) Math.PI);
		scene.extract(this.particles, toPreview, billboard, toPreview.getScale(new Vector3f()).x());
		if (!this.particles.isEmpty()) {
			collector.submitQuadParticleGroup(this.particles);
		}

		if (state.spawnPoints() && !PreviewSpawnPoints.isEmpty(scene)) {
			collector.submitCustomGeometry(new PoseStack(), RenderTypes.debugQuads(), (pose, consumer) -> PreviewSpawnPoints.add(consumer, scene, toPreview, 1.0F));
		}
	}
	//?} else {
	/*@Override
	protected void renderToTexture(ItemPreviewRenderState state, PoseStack poseStack) {
		PreviewScene scene = state.scene();
		Minecraft.getInstance().gameRenderer.getLighting().setupFor(scene.getItemState().usesBlockLight() ? Lighting.Entry.ITEMS_3D : Lighting.Entry.ITEMS_FLAT);

		poseStack.scale(1.0F, -1.0F, -1.0F);
		poseStack.mulPose(state.view());

		int fullBright = 0xF000F0;
		if (!scene.getItemState().isEmpty()) {
			FeatureRenderDispatcher dispatcher = Minecraft.getInstance().gameRenderer.getFeatureRenderDispatcher();
			scene.getItemState().submit(poseStack, dispatcher.getSubmitNodeStorage(), fullBright, OverlayTexture.NO_OVERLAY, 0);
			dispatcher.renderAllFeatures();
			this.bufferSource.endBatch();
		}

		Matrix4f toPreview = new Matrix4f(poseStack.last().pose());
		Quaternionf billboard = new Quaternionf().rotationX((float) Math.PI);
		float sizeScale = toPreview.getScale(new Vector3f()).x();

		Map<Identifier, List<ItemParticle>> particlesByAtlas = new LinkedHashMap<>();
		for (ItemParticle particle : scene.getParticles()) {
			particlesByAtlas.computeIfAbsent(particle.getAtlasId(), (id) -> new ArrayList<>()).add(particle);
		}
		for (Map.Entry<Identifier, List<ItemParticle>> entry : particlesByAtlas.entrySet()) {
			VertexConsumer consumer = this.bufferSource.getBuffer(getParticleType(entry.getKey()));
			for (ItemParticle particle : entry.getValue()) {
				particle.renderInPreview(consumer, toPreview, billboard, scene.getTickProgress(), sizeScale);
			}
			this.bufferSource.endBatch();
		}

		if (state.spawnPoints() && !PreviewSpawnPoints.isEmpty(scene)) {
			PreviewSpawnPoints.add(this.bufferSource.getBuffer(RenderTypes.debugQuads()), scene, toPreview, 1.0F);
			this.bufferSource.endBatch();
		}
	}

	private static RenderType getParticleType(Identifier atlas) {
		return PARTICLE_TYPES.computeIfAbsent(atlas, (id) -> RenderType.create("item_particles_preview_particles", RenderSetup.builder(RenderPipelines.TRANSLUCENT_PARTICLE).withTexture("Sampler0", id).useLightmap().createRenderSetup()));
	}
	*///?}

	@Override
	protected float getTranslateY(int height, int guiScale) {
		return height / 2.0F;
	}

	@Override
	protected String getTextureLabel() {
		return "item particles editor preview";
	}
}
//?}
