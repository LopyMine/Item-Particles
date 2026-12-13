package net.lopymine.itp.element.spawner;

import java.util.Collection;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

public record FallbackSpawnArea(IParticleSpawnArea primary, IParticleSpawnArea fallback) implements IParticleSpawnArea {

	@Override
	public IParticleSpawnArea resolve(Collection<Identifier> textures) {
		return this.primary.coversAny(textures) ? this.primary.resolve(textures) : this.fallback.resolve(textures);
	}

	@Override
	public boolean covers(Identifier texture) {
		return this.primary.covers(texture) || this.fallback.covers(texture);
	}

	@Override
	@Nullable
	public IParticleSpawnPos getRandomPos(Identifier texture, RandomSource random) {
		return this.primary.covers(texture) ? this.primary.getRandomPos(texture, random) : this.fallback.getRandomPos(texture, random);
	}
}
