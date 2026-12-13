package net.lopymine.itp.editor.preview;

import java.util.*;
import lombok.*;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.config.particle.*;
import net.lopymine.itp.element.predicate.*;
import net.lopymine.itp.element.spawner.*;
import net.lopymine.itp.element.texture.provider.ITextureProvider;
import net.lopymine.itp.manager.ItemParticleManager;
import net.lopymine.itp.manager.ItemParticleManager.*;
import net.lopymine.itp.particle.ItemParticle;
import net.lopymine.itp.utils.TickUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

//? if >=1.21.4 {
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.item.ItemStackRenderState;
//?}
//? if >=26.2 {
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
//?}

public class PreviewScene {

	private final List<Source> sources = new ArrayList<>();
	private final List<ParticleSpawner> spawners = new ArrayList<>();
	private final List<ItemParticle> particles = new ArrayList<>();
	//? if >=1.21.4 {
	@Getter
	private final ItemStackRenderState itemState = new ItemStackRenderState();
	//?}
	private final Quaternionf facing = new Quaternionf();

	@Getter
	private PreviewDisplayMode mode = PreviewDisplayMode.DROPPED_ITEM;
	private ItemStack stack = ItemStack.EMPTY;
	@Nullable
	private SpawnPositions spawnPositions;
	@Getter
	private final Vector3f center = new Vector3f();
	@Getter
	private float size;
	private boolean itemDirty = true;
	@Getter
	@Nullable
	private SpawnPoint lastSpawnPoint;
	private final List<Vector3fc> areaPoints = new ArrayList<>();
	private boolean areaPointsDirty = true;

	@Setter
	private double ticksPerSecond = 20.0D;
	private double tickAccumulator;
	@Getter
	private float tickProgress;

	public void setSource(@Nullable ParticleConfig config, Collection<ParticleHolder> holders) {
		this.setSources(config == null ? List.of() : List.of(new Source(config, holders)));
	}

	public void setSources(List<Source> sources) {
		this.sources.clear();
		this.sources.addAll(sources);
		this.rebuild();
	}

	public boolean hasSource(@Nullable ParticleConfig config) {
		if (config == null) {
			return this.sources.isEmpty();
		}
		return this.sources.size() == 1 && this.sources.get(0).config() == config;
	}

	public void rebuild() {
		this.particles.clear();
		this.spawners.clear();
		this.lastSpawnPoint = null;
		this.areaPointsDirty = true;
		for (Source source : this.sources) {
			ITextureProvider.CACHED_SPRITES.remove(source.config());
			for (ParticleHolder holder : source.holders()) {
				holder.getSpawnArea().invalidate();
				this.spawners.add(holder.createSpawner(source.config()::createParticle));
			}
		}
	}

	public void setMode(PreviewDisplayMode mode) {
		if (this.mode == mode) {
			return;
		}
		this.mode = mode;
		this.itemDirty = true;
		this.particles.clear();
	}

	public void setFacing(Quaternionfc facing) {
		this.facing.set(facing);
	}

	public boolean hasItem() {
		//? if >=1.21.4 {
		return !this.stack.isEmpty() && !this.itemState.isEmpty();
		//?} else {
		/*return !this.stack.isEmpty();
		*///?}
	}

	public void advance(ItemStack stack) {
		this.updateItem(stack);

		int maxTicksPerFrame = 20;
		this.tickAccumulator += TickUtils.getRealtimeDeltaTicks() * (this.ticksPerSecond / 20.0D);
		int ticks = (int) this.tickAccumulator;
		if (ticks > maxTicksPerFrame) {
			ticks = maxTicksPerFrame;
			this.tickAccumulator = ticks;
		}

		for (int i = 0; i < ticks; i++) {
			this.tick();
		}

		this.tickAccumulator -= ticks;
		this.tickProgress = (float) this.tickAccumulator;
	}

	public void spawn(boolean single) {
		if (!this.canSpawn()) {
			return;
		}
		this.runSafely(() -> {
			SpawnContext context = SpawnContext.preview(this.stack, this.mode.getCategory());
			for (ParticleSpawner spawner : this.getMatchingSpawners()) {
				List<ItemParticleRequest> requests = spawner.spawn(context);
				this.spawnParticles(single && !requests.isEmpty() ? requests.subList(0, 1) : requests);
			}
		});
	}

	public void clear() {
		this.particles.clear();
	}

	private void tick() {
		if (Minecraft.getInstance().level == null) {
			this.particles.clear();
			return;
		}
		this.runSafely(() -> {
			if (this.canSpawn()) {
				SpawnContext context = SpawnContext.preview(this.stack, this.mode.getCategory());
				for (ParticleSpawner spawner : this.getMatchingSpawners()) {
					this.spawnParticles(spawner.tickAndSpawn(context));
				}
			}

			Iterator<ItemParticle> iterator = this.particles.iterator();
			while (iterator.hasNext()) {
				ItemParticle particle = iterator.next();
				particle.tick();
				if (!particle.isAlive()) {
					iterator.remove();
				}
			}
		});
	}

	private boolean canSpawn() {
		return Minecraft.getInstance().level != null && !this.spawners.isEmpty() && this.hasItem() && this.spawnPositions != null;
	}

	private void spawnParticles(List<ItemParticleRequest> requests) {
		if (this.spawnPositions == null) {
			return;
		}
		int maxParticles = 4096;
		for (ItemParticleRequest request : requests) {
			IParticleSpawnArea area = request.getSpawnArea();
			if (area == null) {
				continue;
			}
			SpawnPoint point = ItemParticleManager.getRandomSpawnPoint(request, area, this.spawnPositions);
			if (point == null) {
				continue;
			}
			Vector3fc position = point.position();
			ItemParticle particle = request.create(position.x(), position.y(), position.z());
			if (particle == null) {
				continue;
			}
			this.lastSpawnPoint = point;
			particle.enablePreview(this.facing);
			particle.tick();
			this.particles.add(particle);
		}
		if (this.particles.size() > maxParticles) {
			this.particles.subList(0, this.particles.size() - maxParticles).clear();
		}
	}

	private List<ParticleSpawner> getMatchingSpawners() {
		EncodedStack encodedStack = new EncodedStack(this.stack);
		List<ParticleSpawner> matching = new ArrayList<>();
		for (ParticleSpawner spawner : this.spawners) {
			ISpawnPredicate condition = spawner.getSpawnCondition();
			if (condition.isAlwaysTrue() || condition.test(encodedStack)) {
				matching.add(spawner);
			}
		}
		return matching;
	}

	private void updateItem(ItemStack stack) {
		if (!this.itemDirty && ItemStack.matches(stack, this.stack)) {
			return;
		}
		this.itemDirty = false;
		this.stack = stack.copy();
		//? if >=1.21.4 {
		this.itemState.clear();
		//?}
		this.spawnPositions = null;
		this.lastSpawnPoint = null;
		this.areaPointsDirty = true;
		this.center.zero();
		this.size = 0.0F;
		if (stack.isEmpty() || Minecraft.getInstance().level == null) {
			return;
		}

		//? if >=1.21.4 {
		Minecraft minecraft = Minecraft.getInstance();
		minecraft.getItemModelResolver().updateForTopItem(this.itemState, stack, this.mode.getDisplayContext(), minecraft.level, null, 0);
		this.spawnPositions = ItemParticleManager.getSpawnPositions(this.itemState, new PoseStack());
		//?} else {
		/*this.spawnPositions = ItemParticleManager.getPreviewSpawnPositions(stack, this.mode.getDisplayContext());
		*///?}
		this.measure(this.spawnPositions);
	}

	private void measure(SpawnPositions positions) {
		Vector3f min = new Vector3f(Float.MAX_VALUE);
		Vector3f max = new Vector3f(-Float.MAX_VALUE);
		boolean any = false;
		for (Map<PixelPos, Vector3fc[]> pixels : positions.map().values()) {
			for (Vector3fc[] centers : pixels.values()) {
				for (Vector3fc point : centers) {
					min.min(point);
					max.max(point);
					any = true;
				}
			}
		}
		if (!any) {
			return;
		}
		min.add(max, this.center).mul(0.5F);
		this.size = Math.max(max.x() - min.x(), Math.max(max.y() - min.y(), max.z() - min.z()));
	}

	public List<Vector3fc> getAreaPoints() {
		if (!this.areaPointsDirty) {
			return this.areaPoints;
		}
		this.areaPointsDirty = false;
		this.areaPoints.clear();
		if (this.spawnPositions == null) {
			return this.areaPoints;
		}

		Set<Vector3fc> points = new LinkedHashSet<>();
		for (ParticleSpawner spawner : this.getMatchingSpawners()) {
			IParticleSpawnArea spawnArea = spawner.getSpawnArea();
			if (spawnArea == null) {
				continue;
			}
			IParticleSpawnArea resolved = spawnArea.resolve(this.spawnPositions.keys());
			for (Map.Entry<Identifier, Map<PixelPos, Vector3fc[]>> entry : this.spawnPositions.map().entrySet()) {
				Map<PixelPos, Vector3fc[]> pixels = entry.getValue();
				for (PixelPos pixel : SpawnAreaPixels.getCovered(resolved, entry.getKey(), pixels.keySet())) {
					Collections.addAll(points, pixels.get(pixel));
				}
			}
		}
		this.areaPoints.addAll(points);
		return this.areaPoints;
	}

	//? if >=26.2 {
	public void extract(QuadParticleRenderState state, Matrix4fc toPreview, Quaternionfc billboard, float sizeScale) {
		for (ItemParticle particle : this.particles) {
			particle.extractInPreview(state, toPreview, billboard, this.tickProgress, sizeScale);
		}
	}
	//?} else {
	/*public List<ItemParticle> getParticles() {
		return Collections.unmodifiableList(this.particles);
	}
	*///?}

	//? if <1.21.4 {
	/*public ItemStack getStack() {
		return this.stack;
	}
	*///?}

	private void runSafely(Runnable runnable) {
		try {
			runnable.run();
		} catch (Exception e) {
			ItemParticles.LOGGER.error("Failed to update the editor preview:", e);
			this.particles.clear();
		}
	}

	public record Source(ParticleConfig config, Collection<ParticleHolder> holders) {

	}
}
