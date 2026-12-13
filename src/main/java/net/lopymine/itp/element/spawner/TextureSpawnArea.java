package net.lopymine.itp.element.spawner;

import java.util.*;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

public record TextureSpawnArea(Map<Identifier, AdvancedSpawnArea> areas, @Nullable AdvancedSpawnArea anyTexture) implements IParticleSpawnArea {

	public static final TextureSpawnArea EMPTY = new TextureSpawnArea(Map.of(), null);
	public static final TextureSpawnArea FULL = new TextureSpawnArea(Map.of(), AdvancedSpawnArea.createFull());

	public static TextureSpawnArea fromPixels(Collection<AdvancedSpawnPos> pixels) {
		Map<Identifier, List<AdvancedSpawnPos>> grouped = new LinkedHashMap<>();
		for (AdvancedSpawnPos pixel : pixels) {
			if (pixel.texture() != null) {
				grouped.computeIfAbsent(ParticleSpawnAreaId.normalizeTexture(pixel.texture()), (key) -> new ArrayList<>()).add(pixel);
			}
		}

		Map<Identifier, AdvancedSpawnArea> areas = new LinkedHashMap<>();
		grouped.forEach((texture, positions) -> areas.put(texture, new AdvancedSpawnArea(positions.toArray(IParticleSpawnPos[]::new))));
		return new TextureSpawnArea(areas, null);
	}

	@Nullable
	public AdvancedSpawnArea get(Identifier texture) {
		AdvancedSpawnArea area = this.areas.get(texture);
		return area != null ? area : this.anyTexture;
	}

	public boolean isEmpty() {
		if (this.anyTexture != null && !this.anyTexture.isEmpty()) {
			return false;
		}
		for (AdvancedSpawnArea area : this.areas.values()) {
			if (!area.isEmpty()) {
				return false;
			}
		}
		return true;
	}

	@Override
	public boolean covers(Identifier texture) {
		AdvancedSpawnArea area = this.get(texture);
		return area != null && !area.isEmpty();
	}

	@Override
	@Nullable
	public IParticleSpawnPos getRandomPos(Identifier texture, RandomSource random) {
		AdvancedSpawnArea area = this.get(texture);
		return area == null ? null : area.getRandomPos(random);
	}
}
