package net.lopymine.itp.editor.preview;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.lopymine.itp.editor.EditorStyle;
import net.lopymine.itp.manager.ItemParticleManager.SpawnPoint;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public class PreviewSpawnPoints {

	public static boolean isEmpty(PreviewScene scene) {
		return scene.getAreaPoints().isEmpty() && scene.getLastSpawnPoint() == null;
	}

	public static void add(VertexConsumer consumer, PreviewScene scene, Matrix4fc toPreview, float pixelSize) {
		float guiScale = (float) Minecraft.getInstance().getWindow().getGuiScale();
		float pointRadius = guiScale * pixelSize;
		float lastPointRadius = guiScale * 2.0F * pixelSize;
		float outlineWidth = Math.max(1.0F, guiScale * 0.5F) * pixelSize;
		float depthBias = guiScale * 2.0F * pixelSize;
		int pointColor = 0xE6FFFFFF;
		int outlineColor = EditorStyle.SPAWN_POINT_OUTLINE_COLOR;
		int lastPointColor = EditorStyle.HIGHLIGHT_COLOR;

		for (Vector3fc point : scene.getAreaPoints()) {
			Vector3f transformed = toPreview.transformPosition(point, new Vector3f());
			addSquare(consumer, transformed, pointRadius + outlineWidth, depthBias, outlineColor);
			addSquare(consumer, transformed, pointRadius, depthBias * 1.5F, pointColor);
		}

		SpawnPoint lastPoint = scene.getLastSpawnPoint();
		if (lastPoint != null) {
			Vector3f last = toPreview.transformPosition(lastPoint.position(), new Vector3f());
			addSquare(consumer, last, lastPointRadius + outlineWidth, depthBias * 2.0F, outlineColor);
			addSquare(consumer, last, lastPointRadius, depthBias * 2.5F, lastPointColor);
		}
	}

	private static void addSquare(VertexConsumer consumer, Vector3fc center, float radius, float depthBias, int color) {
		float z = center.z() + depthBias;
		addVertex(consumer, center.x() - radius, center.y() - radius, z, color);
		addVertex(consumer, center.x() - radius, center.y() + radius, z, color);
		addVertex(consumer, center.x() + radius, center.y() + radius, z, color);
		addVertex(consumer, center.x() + radius, center.y() - radius, z, color);
	}

	private static void addVertex(VertexConsumer consumer, float x, float y, float z, int color) {
		//? if >=1.21 {
		consumer.addVertex(x, y, z).setColor(color);
		//?} else {
		/*consumer.vertex(x, y, z).color(color).endVertex();
		*///?}
	}
}
