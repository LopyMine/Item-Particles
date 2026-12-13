package net.lopymine.itp.element.spawner;

import java.util.List;
import net.lopymine.itp.element.predicate.ISpawnPredicate;
import net.lopymine.itp.manager.ItemParticleManager.ItemParticleRequest;
import org.jetbrains.annotations.Nullable;

public interface IParticleSpawner {

	List<ItemParticleRequest> tickAndSpawn(SpawnContext context);

	List<ItemParticleRequest> spawn(SpawnContext context);

	void resetCooldown();

	ISpawnPredicate getSpawnCondition();

	@Nullable
	IParticleSpawnArea getSpawnArea();

}
