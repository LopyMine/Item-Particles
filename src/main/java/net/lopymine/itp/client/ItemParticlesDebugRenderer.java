package net.lopymine.itp.client;

import java.util.List;
import net.lopymine.itp.utils.GameRendererUtils;
import net.lopymine.mossylib.utils.ArgbUtils;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
//? if >=1.21.11 {
import net.minecraft.gizmos.Gizmos;
//?} else {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.debug.DebugRenderer;
*///?}

public class ItemParticlesDebugRenderer {

	public static final int AREA_POINT_COLOR = ArgbUtils.getArgb(230, 255, 255, 255);
	public static final int LAST_POINT_COLOR = ArgbUtils.getArgb(255, 255, 221, 0);
	public static final int POINT_OUTLINE_COLOR = ArgbUtils.getArgb(192, 0, 0, 0);

	private ItemParticlesDebugRenderer() { }

	public static boolean isEnabled() {
		return SpawnPointsDebug.isEnabled();
	}

	//? if >=1.21.11 {
	public static void emitGizmos() {
		if (!isEnabled()) {
			return;
		}

		float areaPointSize = 4.0F;
		float lastPointSize = 9.0F;
		Vec3 camera = GameRendererUtils.getPosition(GameRendererUtils.getMainCamera());
		visitPoints(camera, (point, last) -> Gizmos.point(point, last ? LAST_POINT_COLOR : AREA_POINT_COLOR, last ? lastPointSize : areaPointSize));
	}
	//?} else {
	/*public static void render(PoseStack poseStack, MultiBufferSource bufferSource) {
		if (!isEnabled()) {
			return;
		}

		float areaPointRadius = 0.004F;
		float lastPointRadius = 0.009F;
		Vec3 camera = GameRendererUtils.getPosition(GameRendererUtils.getMainCamera());
		visitPoints(camera, (point, last) -> renderPoint(poseStack, bufferSource, point.subtract(camera), last ? LAST_POINT_COLOR : AREA_POINT_COLOR, last ? lastPointRadius : areaPointRadius));
	}

	private static void renderPoint(PoseStack poseStack, MultiBufferSource bufferSource, Vec3 point, int color, float radius) {
		DebugRenderer.renderFilledBox(
				poseStack,
				bufferSource,
				point.x() - radius,
				point.y() - radius,
				point.z() - radius,
				point.x() + radius,
				point.y() + radius,
				point.z() + radius,
				ArgbUtils.getRed(color) / 255.0F,
				ArgbUtils.getGreen(color) / 255.0F,
				ArgbUtils.getBlue(color) / 255.0F,
				ArgbUtils.getAlpha(color) / 255.0F
		);
	}
	*///?}

	private static void visitPoints(Vec3 camera, PointVisitor visitor) {
		SpawnPointsDebug.PointsVisitor entryVisitor = (points, lastPoint) -> visitEntry(camera, points, lastPoint, visitor);
		SpawnPointsDebug.forEachVisible(false, entryVisitor);
	}

	private static void visitEntry(Vec3 camera, List<Vec3> points, @Nullable Vec3 lastPoint, PointVisitor visitor) {
		for (Vec3 point : points) {
			visitor.visit(towardsCamera(point, camera), false);
		}
		if (lastPoint != null) {
			visitor.visit(towardsCamera(lastPoint, camera), true);
		}
	}

	private static Vec3 towardsCamera(Vec3 point, Vec3 camera) {
		double depthBias = 0.004D;
		Vec3 direction = camera.subtract(point);
		double length = direction.length();
		if (length < depthBias) {
			return point;
		}
		return point.add(direction.scale(depthBias / length));
	}

	@FunctionalInterface
	private interface PointVisitor {

		void visit(Vec3 point, boolean last);

	}
}
