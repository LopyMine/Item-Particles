package net.lopymine.itp.manager;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import java.util.Map.Entry;
import java.util.function.Function;
import lombok.*;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.client.*;
import net.lopymine.itp.config.ItemParticlesConfig;
import net.lopymine.itp.config.particle.ParticleConfig;
import net.lopymine.itp.element.controller.color.ColorController;
import net.lopymine.itp.element.spawner.*;
import net.lopymine.itp.manager.ItemParticleManager.ItemParticleRequest;
import net.lopymine.itp.particle.ItemParticle;
import net.lopymine.itp.resourcepack.manager.ParticlesConfigsManager;
import net.lopymine.itp.texel.ModelTexelScanner;
import net.lopymine.itp.utils.*;
import net.lopymine.itp.utils.mixin.RenderStateWithUUID;
import net.lopymine.mossylib.loader.MossyLoader;
import net.lopymine.mossylib.logger.MossyLogger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
//? if >=1.21.4 {
import net.minecraft.client.renderer.entity.state.*;
import net.minecraft.client.renderer.item.ItemStackRenderState;
//?}
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import org.joml.*;
import org.jspecify.annotations.Nullable;

@Getter
@Setter
public class ItemParticleManager extends AbstractElementsManager<ItemParticle, ItemParticleRequest> {

	private static final ItemParticleManager INSTANCE = new ItemParticleManager();


	private final Map<UUID, Map<HumanoidArm, List<ItemParticleRequest>>> entityArmParticles = new HashMap<>();
	private final Map<UUID, List<ItemParticleRequest>> droppedItemParticles = new HashMap<>();
	private final Map<UUID, List<ItemParticleRequest>> itemFrameParticles = new HashMap<>();
	private final Map<BlockPos, Map<Integer, List<ItemParticleRequest>>> shelfParticles = new HashMap<>();
	private final Map<BlockPos, List<ItemStack>> trackedShelfItems = new HashMap<>();
	private final Set<IParticleSpawner> tickedSpawners = new HashSet<>();
	private final Set<IParticleSpawner> skippedSpawners = new HashSet<>();
	private Vec3 cameraPos = Vec3.ZERO;
	//? if >=1.21.4 {
	@Nullable
	private ItemClusterRenderState currentDroppedRenderState;
	//?} else {
	/*@Nullable
	private ItemEntity currentDroppedItemEntity;
	*///?}
	//? if <1.21.4 {
	/*private final List<Runnable> pendingFirstPersonRequests = new ArrayList<>();
	*///?}

	private ItemParticleManager() { }

	public static ItemParticleManager getInstance() {
		return INSTANCE;
	}

	public void startValidation() {
		if (!MossyLoader.isDevelopmentEnvironment() || !ItemParticlesConfig.getInstance().getMainConfig().isDebugModeEnabled()) {
			return;
		}
		if (Minecraft.getInstance().level == null) {
			return;
		}
		ItemParticlesClient.setValidationEnabled(true);

		try {
			for (Entry<ResourceKey<Item>, Item> entry : BuiltInRegistries.ITEM.entrySet()) {
				Item item = entry.getValue();
				if (Minecraft.getInstance().level == null) {
					break;
				}

				ItemStack stack = item.getDefaultInstance();
				if (stack.isEmpty()) {
					continue;
				}

				ItemDisplayContext displayContext = ItemDisplayContext.FIXED;
				ItemParticlesClient.CURRENT_STACK = "%s [%s]".formatted(item.getDescriptionId(), displayContext.getSerializedName());
				List<ItemParticleRequest> particleRequests = this.createParticleRequests(null, stack, SpawnCategory.DROPPED_ITEM, Vec3.ZERO, Vec3.ZERO);

				//? if >=1.21.4 {
				ItemStackRenderState state = new ItemStackRenderState();
				Minecraft.getInstance().getItemModelResolver().updateForTopItem(state, stack, displayContext, null, null, 0);
				SpawnPositions spawnPositions = getSpawnPositions(state, new PoseStack());
				//?} else {
				/*SpawnPositions spawnPositions = getSpawnPositions(stack, displayContext, new PoseStack(), null, 0);
				*///?}
				this.acceptItemParticles(null, spawnPositions, particleRequests, null);
			}
		} finally {
			ItemParticlesClient.CURRENT_STACK = null;
			ItemParticlesClient.setValidationEnabled(false);
		}
	}

	@Nullable
	public static Vector3fc getRandomPosVector(ItemParticleRequest request, IParticleSpawnArea spawnArea, SpawnPositions spawnPositions) {
		SpawnPoint point = getRandomSpawnPoint(request, spawnArea, spawnPositions);
		return point == null ? null : point.position();
	}

	@Nullable
	public static SpawnPoint getRandomSpawnPoint(ItemParticleRequest request, IParticleSpawnArea spawnArea, SpawnPositions spawnPositions) {
		ArrayList<Identifier> keys = spawnPositions.keys;
		if (keys.isEmpty()) {
			return null;
		}

		IParticleSpawnArea area = spawnArea.resolve(keys);
		if (ItemParticlesClient.isValidationEnabled() && !area.coversAny(keys)) {
			ItemParticlesClient.logValidationError("No spawn pos for any of rendered textures {}, for {} from {}", keys, ItemParticlesClient.CURRENT_STACK, getValidationSource(request));
		}

		Identifier actualTexture = keys.get(request.random.nextInt(0, keys.size()));

		IParticleSpawnPos pos = area.getRandomPos(actualTexture, request.getRandom());
		if (pos == null) {
			return null;
		}

		Map<PixelPos, Vector3fc[]> map = spawnPositions.map.get(actualTexture);
		if (map == null) {
			if (ItemParticlesClient.isValidationEnabled()) {
				ItemParticlesClient.logValidationError("No pixels map for texture {}, for {} from {}", actualTexture, ItemParticlesClient.CURRENT_STACK, getValidationSource(request));
			}
			return null;
		}

		PixelPos pixel;
		Vector3fc[] array;
		if (pos == AdvancedSpawnPos.FULL_POS) {
			List<PixelPos> pixels = new ArrayList<>(map.keySet());
			pixel = pixels.get(request.getRandom().nextInt(0, pixels.size()));
			array = map.get(pixel);
		} else {
			pixel = new PixelPos(pos.x(), pos.y());
			array = pos.get(request, map);
		}

		if (array == null || array.length == 0) {
			if (ItemParticlesClient.isValidationEnabled()) {
				ItemParticlesClient.logValidationError("No position vectors for pixel [{}, {}] of texture {}, for {} from {}", pos.x(), pos.y(), actualTexture, ItemParticlesClient.CURRENT_STACK, getValidationSource(request));
			}
			return null;
		}

		int face = request.getRandom().nextInt(array.length);
		return new SpawnPoint(actualTexture, pixel, face, array[face]);
	}

	private static String getValidationSource(ItemParticleRequest request) {
		ParticleSpawner spawner = request.getSpawner();
		if (spawner == null) {
			return "unknown spawner";
		}

		if (spawner.getSpawnArea() instanceof TextureSpawnArea area) {
			return "%s, configured textures: %s".formatted(spawner.getSource(), area.areas().keySet());
		}

		return String.valueOf(spawner.getSource());
	}

	//? if >=1.21.4 {
	public static SpawnPositions getSpawnPositions(ItemStackRenderState state, PoseStack poseStack) {
	//?} else {
	/*private static SpawnPositions getSpawnPositions(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack, @Nullable LivingEntity entity, int seed) {
	*///?}
		Map<Identifier, Map<PixelPos, Vector3fc[]>> map = new HashMap<>();

		//? if >=1.21.4 {
		ModelTexelScanner.visitPixels(state, poseStack, collectSpawnPositions(map));
		//?} elif >=1.21 {
		/*ModelTexelScanner.visitPixels(stack, displayContext, poseStack, entity, seed, collectSpawnPositions(map));
		*///?} else {
		/*ModelTexelScanner.visitPixels(stack, displayContext, getLevelPose(poseStack), entity, seed, collectSpawnPositions(map));
		*///?}

		return new SpawnPositions(map, new ArrayList<>(map.keySet()));
	}

	//? if <1.21.4 {
	/*private static int getModelSeed(LivingEntity entity, ItemDisplayContext displayContext) {
		return entity.getId() + displayContext.ordinal();
	}

	public static SpawnPositions getPreviewSpawnPositions(ItemStack stack, ItemDisplayContext displayContext) {
		Map<Identifier, Map<PixelPos, Vector3fc[]>> map = new HashMap<>();
		ModelTexelScanner.visitPixels(stack, displayContext, new PoseStack(), null, 0, collectSpawnPositions(map));
		return new SpawnPositions(map, new ArrayList<>(map.keySet()));
	}
	*///?}

	//? if <1.21 {
	/*private static PoseStack getLevelPose(PoseStack viewPose) {
		Matrix4f viewToLevel = GameRendererUtils.getViewRotationMatrix(new Matrix4f()).invert();

		PoseStack pose = new PoseStack();
		pose.last().pose().set(viewToLevel).mul(viewPose.last().pose());
		pose.last().normal().set(viewToLevel).mul(viewPose.last().normal());
		return pose;
	}
	*///?}

	private static ModelTexelScanner.PixelVisitor collectSpawnPositions(Map<Identifier, Map<PixelPos, Vector3fc[]>> map) {
		return (texture, x, y, argb, position, faceCenters) -> {
			PixelPos pos = new PixelPos(x, y);

			map.computeIfAbsent(ParticleSpawnAreaId.normalizeTexture(texture), (key) -> new HashMap<>()).put(pos, faceCenters);
		};
	}

	@Override
	protected MossyLogger getLogger() {
		return ItemParticles.LOGGER;
	}

	@Override
	protected String getModName() {
		return ItemParticles.MOD_NAME;
	}

	//? if >=1.21.4 {
	public void acceptDroppedItemParticleRequests(ItemStackRenderState state, PoseStack poseStack, ItemClusterRenderState renderState) {
		this.currentDroppedRenderState = null;
		UUID uuid = ((RenderStateWithUUID) renderState).itemParticles$getUUID();
		if (uuid == null) {
			return;
		}
		List<ItemParticleRequest> requests = this.droppedItemParticles.remove(uuid);
		if (isNothingToAccept(uuid, requests)) {
			return;
		}
		this.acceptItemParticles(uuid, getSpawnPositions(state, poseStack), requests, null);
	}

	public void acceptItemFrameParticleRequests(ItemStackRenderState state, PoseStack poseStack, ItemFrameRenderState renderState) {
		UUID uuid = ((RenderStateWithUUID) renderState).itemParticles$getUUID();
		if (uuid == null) {
			return;
		}
		List<ItemParticleRequest> requests = this.itemFrameParticles.remove(uuid);
		if (isNothingToAccept(uuid, requests)) {
			return;
		}
		this.acceptItemParticles(uuid, getSpawnPositions(state, poseStack), requests, null);
	}
	//?} else {
	/*public void acceptDroppedItemParticleRequests(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack, ItemEntity itemEntity) {
		this.currentDroppedItemEntity = null;
		List<ItemParticleRequest> requests = this.droppedItemParticles.remove(itemEntity.getUUID());
		if (isNothingToAccept(itemEntity.getUUID(), requests)) {
			return;
		}
		this.acceptItemParticles(itemEntity.getUUID(), getSpawnPositions(stack, displayContext, poseStack, null, itemEntity.getId()), requests, null);
	}

	public void acceptItemFrameParticleRequests(ItemStack stack, PoseStack poseStack, ItemFrame itemFrame) {
		List<ItemParticleRequest> requests = this.itemFrameParticles.remove(itemFrame.getUUID());
		if (isNothingToAccept(itemFrame.getUUID(), requests)) {
			return;
		}
		this.acceptItemParticles(itemFrame.getUUID(), getSpawnPositions(stack, ItemDisplayContext.FIXED, poseStack, null, itemFrame.getId()), requests, null);
	}
	*///?}

	//? if >=1.21.9 {
	public void acceptShelfItemParticleRequests(ItemStackRenderState state, PoseStack poseStack, BlockPos blockPos, int slot) {
		Map<Integer, List<ItemParticleRequest>> slots = this.shelfParticles.get(blockPos);
		List<ItemParticleRequest> requests = slots == null ? null : slots.remove(slot);
		if (slots != null && slots.isEmpty()) {
			this.shelfParticles.remove(blockPos);
		}

		Object key = SpawnPointsDebug.shelfKey(blockPos, slot);
		if (isNothingToAccept(key, requests)) {
			return;
		}
		this.acceptItemParticles(key, getSpawnPositions(state, poseStack), requests, null);
	}
	//?}

	public void trackShelfItems(BlockPos blockPos, List<ItemStack> items) {
		this.trackedShelfItems.put(blockPos.immutable(), new ArrayList<>(items));
	}

	//? if >=1.21.4 {
	public void acceptArmedItemParticleRequests(ItemStackRenderState state, PoseStack poseStack, HumanoidArm arm, ArmedEntityRenderState entityState) {
		UUID uuid = ((RenderStateWithUUID) entityState).itemParticles$getUUID();
		if (uuid == null || isFirstPersonCameraEntity(uuid)) {
			return;
		}
		List<ItemParticleRequest> requests = this.pollArmRequests(uuid, arm);
		Object key = SpawnPointsDebug.armKey(uuid, arm);
		if (isNothingToAccept(key, requests)) {
			return;
		}
		this.acceptItemParticles(key, getSpawnPositions(state, poseStack), requests, null);
	}
	//?} else {
	/*public void acceptArmedItemParticleRequests(ItemStack stack, PoseStack poseStack, HumanoidArm arm, LivingEntity entity) {
		if (isFirstPersonCameraEntity(entity)) {
			return;
		}
		List<ItemParticleRequest> requests = this.pollArmRequests(entity.getUUID(), arm);
		Object key = SpawnPointsDebug.armKey(entity.getUUID(), arm);
		if (isNothingToAccept(key, requests)) {
			return;
		}

		ItemDisplayContext displayContext = arm == HumanoidArm.RIGHT ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND;

		this.acceptItemParticles(key, getSpawnPositions(stack, displayContext, poseStack, entity, getModelSeed(entity, displayContext)), requests, null);
	}
	*///?}

	//? if >=1.21.4 {
	public void acceptFirstPersonItemParticleRequests(ItemStackRenderState state, PoseStack poseStack, ItemDisplayContext displayContext, LivingEntity entity) {
	//?} else {
	/*public void acceptFirstPersonItemParticleRequests(ItemStack stack, PoseStack poseStack, ItemDisplayContext displayContext, LivingEntity entity) {
	*///?}
		HumanoidArm arm = switch (displayContext) {
			case FIRST_PERSON_RIGHT_HAND -> HumanoidArm.RIGHT;
			case FIRST_PERSON_LEFT_HAND -> HumanoidArm.LEFT;
			// Punchy moment
			case THIRD_PERSON_RIGHT_HAND -> isFirstPersonCameraEntity(entity) ? HumanoidArm.RIGHT : null;
			case THIRD_PERSON_LEFT_HAND -> isFirstPersonCameraEntity(entity) ? HumanoidArm.LEFT : null;
			default -> null;
		};

		if (arm == null) {
			return;
		}

		List<ItemParticleRequest> requests = this.pollArmRequests(entity.getUUID(), arm);
		Object key = SpawnPointsDebug.armKey(entity.getUUID(), arm);
		if (isNothingToAccept(key, requests)) {
			return;
		}

		//? if >=1.21.4 {
		this.acceptItemParticles(key, getSpawnPositions(state, poseStack), requests, FirstPersonSpace.getToLevel(new Matrix4f()));
		//?} else {
		/*PoseStack pose = new PoseStack();
		pose.last().pose().set(poseStack.last().pose());
		pose.last().normal().set(poseStack.last().normal());
		this.pendingFirstPersonRequests.add(() -> this.acceptItemParticles(key, getSpawnPositions(stack, displayContext, pose, entity, getModelSeed(entity, displayContext)), requests, FirstPersonSpace.getToLevel(new Matrix4f())));
		*///?}
	}

	//? if <1.21.4 {
	/*public void acceptPendingFirstPersonItemParticleRequests() {
		for (Runnable request : this.pendingFirstPersonRequests) {
			request.run();
		}
		this.pendingFirstPersonRequests.clear();
	}
	*///?}

	@Nullable
	private List<ItemParticleRequest> pollArmRequests(UUID uuid, HumanoidArm arm) {
		Map<HumanoidArm, List<ItemParticleRequest>> map = this.entityArmParticles.get(uuid);
		if (map == null || map.isEmpty()) {
			return null;
		}

		List<ItemParticleRequest> requests = map.remove(arm);
		if (map.isEmpty()) {
			this.entityArmParticles.remove(uuid);
		}
		return requests;
	}

	private static boolean isNothingToAccept(Object key, @Nullable List<ItemParticleRequest> requests) {
		return (requests == null || requests.isEmpty()) && !SpawnPointsDebug.isTracked(key);
	}

	private void acceptItemParticles(@Nullable Object key, SpawnPositions spawnPositions, @Nullable List<ItemParticleRequest> requests, @Nullable Matrix4f transform) {
		if (SpawnPointsDebug.isTracked(key)) {
			SpawnPointsDebug.updatePoints(key, spawnPositions, transform, GameRendererUtils.getPosition(GameRendererUtils.getMainCamera()));
		}

		if (requests == null || requests.isEmpty()) {
			if (ItemParticlesClient.isValidationEnabled()) {
				ItemParticlesClient.logValidationError("No particles were spawned for {}", ItemParticlesClient.CURRENT_STACK);
			}
			return;
		}
		if (spawnPositions.map.isEmpty() || spawnPositions.keys.isEmpty()) {
			if (ItemParticlesClient.isValidationEnabled()) {
				ItemParticlesClient.logValidationError("No spawn positions were found for {}", ItemParticlesClient.CURRENT_STACK);
			}
			return;
		}

		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		Vec3 camera = GameRendererUtils.getPosition(GameRendererUtils.getMainCamera());
		if (level == null) {
			return;
		}

		for (ItemParticleRequest request : requests) {
			IParticleSpawnArea spawnArea = request.getSpawnArea();
			if (spawnArea == null) {
				if (ItemParticlesClient.isValidationEnabled()) {
					ItemParticlesClient.logValidationError("No spawn area for {}", ItemParticlesClient.CURRENT_STACK);
				}
				continue;
			}

			SpawnPoint point = getRandomSpawnPoint(request, spawnArea, spawnPositions);
			if (point == null) {
				continue;
			}

			Vector3fc vector = point.position();
			if (transform != null) {
				vector = transform.transformPosition(new Vector3f(vector));
			}

			ItemParticle particle = request.create(vector.x() + camera.x(), vector.y() + camera.y(), vector.z() + camera.z());
			if (particle == null) {
				if (ItemParticlesClient.isValidationEnabled()) {
					ItemParticlesClient.logValidationError("Failed to create particle from request for {}", ItemParticlesClient.CURRENT_STACK);
				}
				continue;
			}

			if (ItemParticlesClient.isValidationEnabled()) {
				continue;
			}

			if (transform != null) {
				particle.setSpawnedInHand(true);
				particle.setHandDepth(FirstPersonParticleRenderer.getViewDepth(camera, particle.getX(), particle.getY(), particle.getZ()));
				FirstPersonParticleRenderer.getInstance().add(particle);
			}

			particle.tick();
			Minecraft.getInstance().particleEngine.add(particle);

			SpawnPointsDebug.markUsed(key, point, camera);
		}
	}

	public void tick() {
		//? if <1.21.4 {
		/*this.pendingFirstPersonRequests.clear();
		*///?}
		this.runSoft(() -> {
			this.cameraPos = GameRendererUtils.getPosition(GameRendererUtils.getMainCamera());
			SpawnPointsDebug.beginTick();
			this.createArmItemParticleRequests();
			this.createDroppedItemParticleRequests();
			this.createItemFrameParticleRequests();
			this.createShelfItemParticleRequests();
			SpawnPointsDebug.endTick();
			this.resetSkippedSpawners();
		}, "ticking_item_particles");
	}

	private void resetSkippedSpawners() {
		this.skippedSpawners.removeAll(this.tickedSpawners);
		for (IParticleSpawner spawner : this.skippedSpawners) {
			spawner.resetCooldown();
		}
		this.skippedSpawners.clear();
		this.tickedSpawners.clear();
	}

	private boolean isOutOfSpawnDistance(SpawnCategory category, Vec3 pos) {
		int distance = ItemParticlesConfig.getInstance().getCoefficientsConfig().getSpawnDistance(category);
		return pos.distanceToSqr(this.cameraPos) > distance * distance;
	}

	private List<ItemParticleRequest> createParticleRequests(@Nullable Object debugKey, ItemStack stack, SpawnCategory category, Vec3 impulse, Vec3 pos) {
		List<IParticleSpawner> particleSpawners = StackSpawnersResolver.resolve(stack);
		if (particleSpawners.isEmpty()) {
			if (ItemParticlesClient.isValidationEnabled()) {
				ItemParticlesClient.logValidationError("No registered particle spawners for {}", ItemParticlesClient.CURRENT_STACK);
			}
			return new ArrayList<>();
		}

		if (!ItemParticlesClient.isValidationEnabled() && this.isOutOfSpawnDistance(category, pos)) {
			this.skippedSpawners.addAll(particleSpawners);
			return new ArrayList<>();
		}

		SpawnPointsDebug.updateAreas(debugKey, particleSpawners);

		SpawnContext context = new SpawnContext(stack, category, impulse.x() * 5, impulse.y() * 5, impulse.z() * 5);
		List<ItemParticleRequest> particles = new ArrayList<>();

		for (IParticleSpawner spawner : particleSpawners) {
			if (ItemParticlesClient.isValidationEnabled()) {
				particles.addAll(spawner.spawn(context));
			} else {
				this.tickedSpawners.add(spawner);
				particles.addAll(spawner.tickAndSpawn(context));
			}
		}

		return particles;
	}

	private void createDroppedItemParticleRequests() {
		this.droppedItemParticles.clear();
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		for (Entity next : level.entitiesForRendering()) {
			if (!(next instanceof ItemEntity itemEntity)) {
				continue;
			}

			ItemStack stack = itemEntity.getItem();
			if (stack.isEmpty()) {
				continue;
			}

			List<ItemParticleRequest> particleRequests = this.createParticleRequests(itemEntity.getUUID(), stack, SpawnCategory.DROPPED_ITEM, getSpeed(itemEntity), itemEntity.position());
			if (particleRequests.isEmpty()) {
				continue;
			}
			this.droppedItemParticles.put(itemEntity.getUUID(), particleRequests);
		}
	}

	private void createItemFrameParticleRequests() {
		this.itemFrameParticles.clear();
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		for (Entity next : level.entitiesForRendering()) {
			if (!(next instanceof ItemFrame itemFrame)) {
				continue;
			}

			ItemStack stack = itemFrame.getItem();
			if (stack.isEmpty()) {
				continue;
			}

			List<ItemParticleRequest> particleRequests = this.createParticleRequests(itemFrame.getUUID(), stack, SpawnCategory.ITEM_FRAME, Vec3.ZERO, itemFrame.position());
			if (particleRequests.isEmpty()) {
				continue;
			}
			this.itemFrameParticles.put(itemFrame.getUUID(), particleRequests);
		}
	}

	private void createShelfItemParticleRequests() {
		this.shelfParticles.clear();
		for (Entry<BlockPos, List<ItemStack>> entry : this.trackedShelfItems.entrySet()) {
			List<ItemStack> items = entry.getValue();
			Vec3 pos = Vec3.atCenterOf(entry.getKey());
			Map<Integer, List<ItemParticleRequest>> slots = new HashMap<>();

			for (int slot = 0; slot < items.size(); slot++) {
				ItemStack stack = items.get(slot);
				if (stack.isEmpty()) {
					continue;
				}

				List<ItemParticleRequest> particleRequests = this.createParticleRequests(SpawnPointsDebug.shelfKey(entry.getKey(), slot), stack, SpawnCategory.SHELF, Vec3.ZERO, pos);
				if (particleRequests.isEmpty()) {
					continue;
				}
				slots.put(slot, particleRequests);
			}

			this.shelfParticles.put(entry.getKey(), slots);
		}
		this.trackedShelfItems.clear();
	}

	private void createArmItemParticleRequests() {
		this.entityArmParticles.clear();
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		for (Entity next : level.entitiesForRendering()) {
			if (!(next instanceof LivingEntity livingEntity)) {
				continue;
			}

			Vec3 impulse = getSpeed(livingEntity);
			SpawnCategory category = getArmSpawnCategory(livingEntity);

			HashMap<HumanoidArm, List<ItemParticleRequest>> map = new HashMap<>();
			for (HumanoidArm arm : HumanoidArm.values()) {
				ItemStack stack = getItemHeldByArm(livingEntity, arm);
				if (stack.isEmpty()) {
					continue;
				}

				List<ItemParticleRequest> particleRequests = this.createParticleRequests(SpawnPointsDebug.armKey(livingEntity.getUUID(), arm), stack, category, impulse, livingEntity.position());
				if (particleRequests.isEmpty()) {
					continue;
				}
				map.putIfAbsent(arm, particleRequests);
			}
			if (!map.isEmpty()) {
				this.entityArmParticles.put(livingEntity.getUUID(), map);
			}
		}
	}

	private static SpawnCategory getArmSpawnCategory(LivingEntity entity) {
		return isFirstPersonCameraEntity(entity) ? SpawnCategory.FIRST_PERSON : SpawnCategory.THIRD_PERSON;
	}

	private static Vec3 getSpeed(Entity entity) {
		//? if >=1.21.9 {
		return entity.getKnownSpeed();
		//?} else {
		/*return entity.getDeltaMovement();
		*///?}
	}

	private static ItemStack getItemHeldByArm(LivingEntity entity, HumanoidArm arm) {
		//? if >=1.21.9 {
		return entity.getItemHeldByArm(arm);
		//?} else {
		/*return entity.getItemInHand(arm == entity.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
		*///?}
	}

	public static boolean isFirstPersonCameraEntity(LivingEntity entity) {
		Minecraft minecraft = Minecraft.getInstance();
		return entity == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson();
	}

	private static boolean isFirstPersonCameraEntity(UUID uuid) {
		Minecraft minecraft = Minecraft.getInstance();
		Entity camera = minecraft.getCameraEntity();
		return camera != null && camera.getUUID().equals(uuid) && minecraft.options.getCameraType().isFirstPerson();
	}

	@Setter
	@Getter
	public static class ItemParticleRequest {

		private RandomSource random = RandomSource.create();
		@Nullable
		private SpawnContext context;
		@Nullable
		private ColorController<ItemParticle> colorController;
		@Nullable
		private ParticleConfig config;
		@Nullable
		private IParticleSpawnArea spawnArea;
		@Nullable
		private ParticleSpawner spawner;

		@Nullable
		public ItemParticle create(double x, double y, double z) {
			if (this.config == null || this.context == null) {
				return null;
			}
			return ItemParticle.create(this, x, y, z);
		}

	}

	public record SpawnPositions(Map<Identifier, Map<PixelPos, Vector3fc[]>> map, ArrayList<Identifier> keys) {

	}

	public record SpawnPoint(Identifier texture, PixelPos pixel, int face, Vector3fc position) {

	}
}
