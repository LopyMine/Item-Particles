package net.lopymine.itp.manager;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.util.*;
import net.lopymine.itp.client.*;
import net.lopymine.itp.particle.ItemParticle;
import net.lopymine.itp.utils.*;
import net.minecraft.client.*;
//? if >=1.21.9 {
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderTypes;
//?} else {
/*import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.*;
*///?}
//? if >=26.1 {
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
//?} elif >=1.21.9 {
/*import net.minecraft.client.renderer.state.QuadParticleRenderState;
*///?}
import net.minecraft.world.phys.Vec3;
import org.joml.*;
//? if >=1.21.9 {
import net.minecraft.client.renderer.SubmitNodeStorage;
//?}
//? if >=26.3 {
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
//?}
//? if >=26.4 {
/*import net.minecraft.client.renderer.RenderPassLayouts;
*///?}

public class FirstPersonParticleRenderer {

	private static final FirstPersonParticleRenderer INSTANCE = new FirstPersonParticleRenderer();

	private final List<ItemParticle> particles = new ArrayList<>();
	//? if >=1.21.9 {
	private final QuadParticleRenderState renderState = new QuadParticleRenderState();
	//?}
	//? if >=26.2 {
	private final SubmitNodeStorage submitNodeStorage = new SubmitNodeStorage();
	//?}

	private FirstPersonParticleRenderer() { }

	public static FirstPersonParticleRenderer getInstance() {
		return INSTANCE;
	}

	public static double getViewDepth(Vec3 cameraPos, double x, double y, double z) {
		//? if >=1.21.9 {
		Vector3fc forward = GameRendererUtils.getMainCamera().forwardVector();
		//?} else {
		/*Vector3fc forward = GameRendererUtils.getMainCamera().getLookVector();
		*///?}
		return (x - cameraPos.x()) * forward.x() + (y - cameraPos.y()) * forward.y() + (z - cameraPos.z()) * forward.z();
	}

	public void add(ItemParticle particle) {
		this.particles.add(particle);
	}

	public void clear() {
		this.particles.clear();
	}

	public void tick() {
		if (Minecraft.getInstance().level != null) {
			return;
		}
		this.clear();
	}

	private static void renderDebugPoints(VertexConsumer consumer, float sizeScale) {
		Matrix4f viewToHand = GameRendererUtils.getViewRotationMatrix(new Matrix4f()).transpose();
		Quaternionf rotation = viewToHand.getNormalizedRotation(new Quaternionf());
		float areaPointRadius = 0.0035F * sizeScale;
		float lastPointRadius = 0.007F * sizeScale;
		float outlineWidth = 0.0012F * sizeScale;
		float depthBias = 0.003F;

		List<Vector3f> areaPoints = new ArrayList<>();
		List<Vector3f> lastPoints = new ArrayList<>();
		SpawnPointsDebug.forEachVisible(true, (points, lastPoint) -> {
			for (Vec3 point : points) {
				areaPoints.add(toHand(point, viewToHand));
			}
			if (lastPoint != null) {
				lastPoints.add(toHand(lastPoint, viewToHand));
			}
		});

		for (Vector3f point : areaPoints) {
			addSquare(consumer, point, rotation, areaPointRadius + outlineWidth, depthBias, ItemParticlesDebugRenderer.POINT_OUTLINE_COLOR);
			addSquare(consumer, point, rotation, areaPointRadius, depthBias * 1.5F, ItemParticlesDebugRenderer.AREA_POINT_COLOR);
		}
		for (Vector3f point : lastPoints) {
			addSquare(consumer, point, rotation, lastPointRadius + outlineWidth, depthBias * 2.0F, ItemParticlesDebugRenderer.POINT_OUTLINE_COLOR);
			addSquare(consumer, point, rotation, lastPointRadius, depthBias * 2.5F, ItemParticlesDebugRenderer.LAST_POINT_COLOR);
		}
	}

	//? if >=1.21.9 {
	private static void submitDebugPoints(SubmitNodeStorage storage, float sizeScale) {
		storage.submitCustomGeometry(new PoseStack(), RenderTypes.debugQuads(), (pose, consumer) -> renderDebugPoints(consumer, sizeScale));
	}
	//?} else {
	/*private static void drawDebugPoints(float sizeScale) {
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.enableDepthTest();
		RenderSystem.disableCull();
		//? if >=1.21 {
		BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		renderDebugPoints(builder, sizeScale);
		MeshData mesh = builder.build();
		if (mesh != null) {
			BufferUploader.drawWithShader(mesh);
		}
		//?} else {
		/^Tesselator tesselator = Tesselator.getInstance();
		BufferBuilder builder = tesselator.getBuilder();
		builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		renderDebugPoints(builder, sizeScale);
		tesselator.end();
		^///?}
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
	}
	*///?}

	private static Vector3f toHand(Vec3 viewPoint, Matrix4f viewToHand) {
		return viewToHand.transformPosition(new Vector3f((float) viewPoint.x(), (float) viewPoint.y(), (float) viewPoint.z()));
	}

	private static void addSquare(VertexConsumer consumer, Vector3fc center, Quaternionfc rotation, float radius, float depthBias, int color) {
		float length = center.length();
		Vector3f biased = new Vector3f(center);
		if (length > depthBias) {
			biased.mul(1.0F - depthBias / length);
		}
		Vector3f corner = new Vector3f();
		addCorner(consumer, biased, rotation, -radius, -radius, corner, color);
		addCorner(consumer, biased, rotation, -radius, radius, corner, color);
		addCorner(consumer, biased, rotation, radius, radius, corner, color);
		addCorner(consumer, biased, rotation, radius, -radius, corner, color);
	}

	private static void addCorner(VertexConsumer consumer, Vector3fc center, Quaternionfc rotation, float x, float y, Vector3f corner, int color) {
		rotation.transform(corner.set(x, y, 0.0F)).add(center);
		//? if >=1.21 {
		consumer.addVertex(corner.x(), corner.y(), corner.z()).setColor(color);
		//?} else {
		/*consumer.vertex(corner.x(), corner.y(), corner.z()).color(color).endVertex();
		*///?}
	}

	//? if >=1.21.9 {
	public void render(float tickProgress/*? if >=26.3 {*/, GpuTextureView depthTextureView/*?}*/) {
		boolean debugPoints = SpawnPointsDebug.hasVisible(true);
		if (this.particles.isEmpty() && !debugPoints) {
			return;
		}

		Camera camera = GameRendererUtils.getMainCamera();

		Matrix4f levelToHand = FirstPersonSpace.getToHand(new Matrix4f());
		float sizeScale = 1.0F / FirstPersonSpace.getFovScale();

		this.renderState.clear();

		Iterator<ItemParticle> iterator = this.particles.iterator();
		boolean any = false;

		while (iterator.hasNext()) {
			ItemParticle particle = iterator.next();

			if (!particle.isAlive()) {
				iterator.remove();
				continue;
			}

			if (!particle.isInFrontOfHand(camera, tickProgress)) {
				continue;
			}

			particle.extractInHandSpace(this.renderState, camera, tickProgress, levelToHand, sizeScale);
			any = true;
		}

		if (!any && !debugPoints) {
			return;
		}

		Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
		modelViewStack.pushMatrix().mul(GameRendererUtils.getViewRotationMatrix(new Matrix4f()));

		FeatureRenderDispatcher dispatcher = GameRendererUtils.getFeatureRenderDispatcher();
		//? if >=26.3 {
		if (any) {
			this.submitNodeStorage.submitQuadParticleGroup(this.renderState);
		}
		if (debugPoints) {
			submitDebugPoints(this.submitNodeStorage, sizeScale);
		}
		try (
				FeatureRenderDispatcher.PreparedFrame frame = dispatcher.prepareFrame(this.submitNodeStorage);
				//? if >=26.4 {
				/*RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Item Particles First Person", RenderPassLayouts.COLOR_DEPTH, Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTextureView(), depthTextureView)
				*///?} else {
				RenderPass renderPass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Item Particles First Person", Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTextureView(), Optional.empty(), depthTextureView, OptionalDouble.empty())
				//?}
		) {
			RenderSystem.bindDefaultUniforms(renderPass);
			FeatureRenderDispatcher.renderAllFeatures(renderPass, frame);
		}
		//?} elif >=26.2 {
		/*if (any) {
			this.submitNodeStorage.submitQuadParticleGroup(this.renderState);
		}
		if (debugPoints) {
			submitDebugPoints(this.submitNodeStorage, sizeScale);
		}
		dispatcher.renderAllFeatures(this.submitNodeStorage);
		*///?} else {
		/*SubmitNodeStorage storage = dispatcher.getSubmitNodeStorage();
		if (any) {
			storage.submitParticleGroup(this.renderState);
		}
		if (debugPoints) {
			submitDebugPoints(storage, sizeScale);
		}
		dispatcher.renderAllFeatures();
		Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
		dispatcher.endFrame();
		*///?}

		modelViewStack.popMatrix();
	}
	//?} else {
	/*public void render(float tickProgress) {
		this.particles.removeIf((particle) -> !particle.isAlive());
		boolean debugPoints = SpawnPointsDebug.hasVisible(true);
		if (this.particles.isEmpty() && !debugPoints) {
			return;
		}

		Camera camera = GameRendererUtils.getMainCamera();

		Matrix4f levelToHand = FirstPersonSpace.getToHand(new Matrix4f());
		float sizeScale = 1.0F / FirstPersonSpace.getFovScale();

		Map<ParticleRenderType, List<ItemParticle>> particlesByType = new LinkedHashMap<>();
		for (ItemParticle particle : this.particles) {
			if (particle.isInFrontOfHand(camera, tickProgress)) {
				particlesByType.computeIfAbsent(particle.getRenderType(), (type) -> new ArrayList<>()).add(particle);
			}
		}

		if (particlesByType.isEmpty() && !debugPoints) {
			return;
		}

		//? if >=1.21 {
		Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
		modelViewStack.pushMatrix().mul(GameRendererUtils.getViewRotationMatrix(new Matrix4f()));
		//?} else {
		/^PoseStack modelViewStack = RenderSystem.getModelViewStack();
		modelViewStack.pushPose();
		modelViewStack.mulPoseMatrix(GameRendererUtils.getViewRotationMatrix(new Matrix4f()));
		^///?}
		RenderSystem.applyModelViewMatrix();

		Minecraft minecraft = Minecraft.getInstance();
		LightTexture lightTexture = minecraft.gameRenderer.lightTexture();
		lightTexture.turnOnLightLayer();
		RenderSystem.enableDepthTest();

		for (Map.Entry<ParticleRenderType, List<ItemParticle>> entry : particlesByType.entrySet()) {
			RenderSystem.setShader(GameRenderer::getParticleShader);
			//? if >=1.21 {
			BufferBuilder builder = entry.getKey().begin(Tesselator.getInstance(), minecraft.getTextureManager());
			if (builder == null) {
				continue;
			}
			//?} else {
			/^Tesselator tesselator = Tesselator.getInstance();
			BufferBuilder builder = tesselator.getBuilder();
			entry.getKey().begin(builder, minecraft.getTextureManager());
			^///?}

			for (ItemParticle particle : entry.getValue()) {
				particle.renderInHandSpace(builder, camera, tickProgress, levelToHand, sizeScale);
			}

			//? if >=1.21 {
			MeshData mesh = builder.build();
			if (mesh != null) {
				BufferUploader.drawWithShader(mesh);
			}
			//?} else {
			/^entry.getKey().end(tesselator);
			^///?}
		}

		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
		lightTexture.turnOffLightLayer();

		if (debugPoints) {
			drawDebugPoints(sizeScale);
		}

		//? if >=1.21 {
		modelViewStack.popMatrix();
		//?} else {
		/^modelViewStack.popPose();
		^///?}
		RenderSystem.applyModelViewMatrix();
	}
	*///?}
}
