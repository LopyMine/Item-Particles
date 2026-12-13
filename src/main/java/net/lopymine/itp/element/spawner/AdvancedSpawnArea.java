package net.lopymine.itp.element.spawner;

import java.util.List;
import net.lopymine.itp.t2o.*;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.*;

public record AdvancedSpawnArea(IParticleSpawnPos[] positions) {

	public static final AdvancedSpawnArea EMPTY = new AdvancedSpawnArea(new IParticleSpawnPos[0]);

	public static AdvancedSpawnArea createFull() {
		return new AdvancedSpawnArea(new IParticleSpawnPos[]{AdvancedSpawnPos.FULL_POS});
	}

	public static AdvancedSpawnArea readFromTexture(@Nullable Identifier texture, @NotNull Identifier mask) {
		List<AdvancedSpawnPos> positions = Texture2ObjectsManager.readFromTexture(
				mask,
				"advanced spawn area",
				Texture2ObjectPixelFilter.NOT_TRANSPARENT,
				(x, y, width, height, color) -> new AdvancedSpawnPos(texture, x, y)
		);

		return new AdvancedSpawnArea(positions.toArray(AdvancedSpawnPos[]::new));
	}

	public boolean isEmpty() {
		return this.positions.length == 0;
	}

	@Nullable
	public IParticleSpawnPos getRandomPos(RandomSource random) {
		if (this.isEmpty()) {
			return null;
		}
		return this.positions[random.nextInt(this.positions.length)];
	}

}
