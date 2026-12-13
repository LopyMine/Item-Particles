package net.lopymine.itp.element.spawner;

import java.util.*;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class SpawnAreaPixels {

	private SpawnAreaPixels() { }

	public static Set<PixelPos> getCovered(IParticleSpawnArea area, Identifier texture, Set<PixelPos> available) {
		if (available.isEmpty() || !area.covers(texture)) {
			return Set.of();
		}
		AdvancedSpawnArea positions = getPositions(area, texture);
		if (positions == null) {
			return available;
		}
		Set<PixelPos> covered = new HashSet<>();
		for (IParticleSpawnPos position : positions.positions()) {
			if (position == AdvancedSpawnPos.FULL_POS) {
				return available;
			}
			PixelPos pixel = new PixelPos(position.x(), position.y());
			if (available.contains(pixel)) {
				covered.add(pixel);
			}
		}
		return covered;
	}

	@Nullable
	private static AdvancedSpawnArea getPositions(IParticleSpawnArea area, Identifier texture) {
		if (area instanceof FallbackSpawnArea fallback) {
			return getPositions(fallback.primary().covers(texture) ? fallback.primary() : fallback.fallback(), texture);
		}
		return area instanceof TextureSpawnArea textureArea ? textureArea.get(texture) : null;
	}
}
