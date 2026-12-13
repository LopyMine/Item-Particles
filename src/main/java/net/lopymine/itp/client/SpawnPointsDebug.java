package net.lopymine.itp.client;

import java.util.*;
import net.lopymine.itp.config.ItemParticlesConfig;
import net.lopymine.itp.element.spawner.*;
import net.lopymine.itp.manager.ItemParticleManager.*;
import net.lopymine.itp.utils.GameRendererUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.*;

public class SpawnPointsDebug {

	private static final Map<Object, Entry> ENTRIES = new HashMap<>();
	private static int tickGeneration;

	private SpawnPointsDebug() { }

	public static boolean isEnabled() {
		return ItemParticlesConfig.getInstance().getMainConfig().isDebugModeEnabled() && !ItemParticlesClient.isValidationEnabled();
	}

	public static void beginTick() {
		if (!isEnabled()) {
			ENTRIES.clear();
			return;
		}
		tickGeneration++;
	}

	public static void endTick() {
		ENTRIES.values().removeIf((entry) -> entry.tickGeneration != tickGeneration);
	}

	public static void updateAreas(@Nullable Object key, List<IParticleSpawner> spawners) {
		if (key == null || !isEnabled()) {
			return;
		}
		Entry entry = ENTRIES.computeIfAbsent(key, (ignored) -> new Entry());
		entry.areas.clear();
		for (IParticleSpawner spawner : spawners) {
			IParticleSpawnArea area = spawner.getSpawnArea();
			if (area != null) {
				entry.areas.add(area);
			}
		}
		entry.tickGeneration = tickGeneration;
	}

	public static boolean isTracked(@Nullable Object key) {
		return key != null && isEnabled() && ENTRIES.containsKey(key);
	}

	public static void updatePoints(@Nullable Object key, SpawnPositions positions, @Nullable Matrix4fc transform, Vec3 camera) {
		Entry entry = key == null ? null : ENTRIES.get(key);
		if (entry == null) {
			return;
		}

		entry.firstPerson = transform != null;
		Matrix4f viewRotation = entry.firstPerson ? GameRendererUtils.getViewRotationMatrix(new Matrix4f()) : null;
		entry.points.clear();
		Set<Vector3fc> covered = new LinkedHashSet<>();
		for (IParticleSpawnArea area : entry.areas) {
			IParticleSpawnArea resolved = area.resolve(positions.keys());
			for (Map.Entry<Identifier, Map<PixelPos, Vector3fc[]>> texture : positions.map().entrySet()) {
				Map<PixelPos, Vector3fc[]> pixels = texture.getValue();
				for (PixelPos pixel : SpawnAreaPixels.getCovered(resolved, texture.getKey(), pixels.keySet())) {
					Collections.addAll(covered, pixels.get(pixel));
				}
			}
		}
		for (Vector3fc point : covered) {
			entry.points.add(toEntrySpace(point, viewRotation, camera));
		}

		entry.lastPosition = null;
		SpawnPoint lastPoint = entry.lastPoint;
		if (lastPoint != null) {
			Map<PixelPos, Vector3fc[]> pixels = positions.map().get(lastPoint.texture());
			Vector3fc[] faces = pixels == null ? null : pixels.get(lastPoint.pixel());
			if (faces != null && lastPoint.face() < faces.length) {
				entry.lastPosition = toEntrySpace(faces[lastPoint.face()], viewRotation, camera);
			}
		}
		entry.seenMillis = Util.getMillis();
	}

	public static void markUsed(@Nullable Object key, SpawnPoint point, Vec3 camera) {
		Entry entry = key == null ? null : ENTRIES.get(key);
		if (entry == null) {
			return;
		}
		entry.lastPoint = point;
		Matrix4f viewRotation = entry.firstPerson ? GameRendererUtils.getViewRotationMatrix(new Matrix4f()) : null;
		entry.lastPosition = toEntrySpace(point.position(), viewRotation, camera);
	}

	public static boolean hasVisible(boolean firstPerson) {
		boolean[] visible = {false};
		forEachVisible(firstPerson, (points, lastPoint) -> visible[0] |= !points.isEmpty() || lastPoint != null);
		return visible[0];
	}

	public static void forEachVisible(boolean firstPerson, PointsVisitor visitor) {
		if (!isEnabled()) {
			return;
		}
		long visibleMillis = 250L;
		long now = Util.getMillis();
		for (Entry entry : ENTRIES.values()) {
			if (entry.firstPerson != firstPerson || now - entry.seenMillis > visibleMillis) {
				continue;
			}
			visitor.visit(entry.points, entry.lastPosition);
		}
	}

	private static Vec3 toEntrySpace(Vector3fc point, @Nullable Matrix4fc viewRotation, Vec3 camera) {
		if (viewRotation == null) {
			return camera.add(point.x(), point.y(), point.z());
		}
		Vector3f view = viewRotation.transformPosition(point, new Vector3f());
		return new Vec3(view.x(), view.y(), view.z());
	}

	public static Object armKey(UUID entity, HumanoidArm arm) {
		return new ArmKey(entity, arm);
	}

	public static Object shelfKey(BlockPos pos, int slot) {
		return new ShelfKey(pos.immutable(), slot);
	}

	@FunctionalInterface
	public interface PointsVisitor {

		void visit(List<Vec3> points, @Nullable Vec3 lastPoint);

	}

	private record ArmKey(UUID entity, HumanoidArm arm) {

	}

	private record ShelfKey(BlockPos pos, int slot) {

	}

	private static class Entry {

		private final List<IParticleSpawnArea> areas = new ArrayList<>();
		private final List<Vec3> points = new ArrayList<>();
		@Nullable
		private SpawnPoint lastPoint;
		@Nullable
		private Vec3 lastPosition;
		private boolean firstPerson;
		private int tickGeneration;
		private long seenMillis;

	}
}
