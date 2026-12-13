package net.lopymine.itp.element.spawner;

import java.util.Collection;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.Nullable;

public interface IParticleSpawnArea {

	boolean covers(Identifier texture);

	@Nullable
	IParticleSpawnPos getRandomPos(Identifier texture, RandomSource random);

	default IParticleSpawnArea resolve(Collection<Identifier> textures) {
		return this;
	}

	default boolean coversAny(Collection<Identifier> textures) {
		for (Identifier texture : textures) {
			if (this.covers(texture)) {
				return true;
			}
		}
		return false;
	}
}
