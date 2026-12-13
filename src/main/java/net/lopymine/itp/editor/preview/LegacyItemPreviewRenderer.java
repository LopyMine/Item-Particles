package net.lopymine.itp.editor.preview;

//? if <1.21.11 {

/*import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.util.*;
import net.lopymine.itp.particle.ItemParticle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.*;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

public class LegacyItemPreviewRenderer {

	public static void render(GuiGraphicsExtractor context, PreviewScene scene, Matrix4fc view, int x0, int y0, int x1, int y1, float scale, boolean spawnPoints) {
		Minecraft minecraft = Minecraft.getInstance();
		ItemRenderer itemRenderer = minecraft.getItemRenderer();
		ItemStack stack = scene.getStack();
		ItemDisplayContext displayContext = scene.getMode().getDisplayContext();
		boolean leftHand = displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || displayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
		int fullBright = LightTexture.FULL_BRIGHT;
		float depth = 1000.0F;

		context.flush();
		context.enableScissor(x0, y0, x1, y1);
		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);

		PoseStack poseStack = context.pose();
		poseStack.pushPose();
		poseStack.translate((x0 + x1) / 2.0F, (y0 + y1) / 2.0F, depth);
		poseStack.scale(scale, -scale, scale);
		//? if >=1.21 {
		poseStack.mulPose(new Matrix4f(view));
		//?} else {
		/^poseStack.mulPoseMatrix(new Matrix4f(view));
		^///?}

		if (itemRenderer.getModel(stack, minecraft.level, null, 0).usesBlockLight()) {
			Lighting.setupFor3DItems();
		} else {
			Lighting.setupForFlatItems();
		}
		itemRenderer.renderStatic(null, stack, displayContext, leftHand, poseStack, context.bufferSource(), minecraft.level, fullBright, OverlayTexture.NO_OVERLAY, 0);
		context.flush();
		Lighting.setupFor3DItems();

		Matrix4f toPreview = new Matrix4f(poseStack.last().pose());
		poseStack.popPose();

		Quaternionf billboard = new Quaternionf().rotationX((float) Math.PI);
		renderParticles(scene, toPreview, billboard, toPreview.getScale(new Vector3f()).x());

		if (spawnPoints && !PreviewSpawnPoints.isEmpty(scene)) {
			PreviewSpawnPoints.add(context.bufferSource().getBuffer(RenderType.debugQuads()), scene, toPreview, 1.0F / (float) minecraft.getWindow().getGuiScale());
			context.flush();
		}

		RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
		context.disableScissor();
	}

	private static void renderParticles(PreviewScene scene, Matrix4fc toPreview, Quaternionfc billboard, float sizeScale) {
		Map<ParticleRenderType, List<ItemParticle>> particlesByType = new LinkedHashMap<>();
		for (ItemParticle particle : scene.getParticles()) {
			particlesByType.computeIfAbsent(particle.getRenderType(), (type) -> new ArrayList<>()).add(particle);
		}
		if (particlesByType.isEmpty()) {
			return;
		}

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
				particle.renderInPreview(builder, toPreview, billboard, scene.getTickProgress(), sizeScale);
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
	}
}
*///?}
