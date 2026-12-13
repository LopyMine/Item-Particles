package net.lopymine.itp.editor.family;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.*;
import java.util.*;
import java.util.Map.Entry;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.Getter;
import lombok.experimental.ExtensionMethod;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.client.ItemParticlesClient;
import net.lopymine.itp.config.particle.*;
import net.lopymine.itp.editor.*;
import net.lopymine.itp.element.spawner.*;
import net.lopymine.itp.element.texture.*;
import net.lopymine.itp.extension.NativeImageExtension;
import net.lopymine.itp.family.*;
import net.lopymine.itp.family.atlas.AtlasSprite;
import net.lopymine.itp.family.atlas.manager.FamilyParticlesAtlasManager;
import net.lopymine.itp.family.generation.*;
import net.lopymine.itp.utils.*;
import net.lopymine.itp.utils.NativeImageUtils.*;
import net.lopymine.itp.utils.iac.*;
import net.lopymine.itp.utils.iac.RenderedItemImage.Pixel;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

@Getter
@ExtensionMethod(NativeImageExtension.class)
public class FamilyPreview {

	private static final AtomicInteger INSTANCES = new AtomicInteger();

	private final PackEditSession session;
	private final String name = "editor_family_preview_%s".formatted(INSTANCES.getAndIncrement());
	private final FamilyParticlesAtlasManager atlas = new FamilyParticlesAtlasManager(this.name);
	private final List<Identifier> registered = new ArrayList<>();
	private final List<TemplatePair> templates = new ArrayList<>();
	private final List<AreaTexture> areaTextures = new ArrayList<>();

	private int generation;
	@Nullable
	private String signature;

	private State state = State.EMPTY;
	@Nullable
	private RenderedItemImage colorSource;
	private boolean recolorDisabled;
	private boolean usesAutoArea;
	private boolean autoAreaEmpty;
	private boolean areaEmpty;
	@Nullable
	private ParticleConfig particleConfig;
	@Nullable
	private ParticleHolder holder;
	@Nullable
	private String problemKey;
	@Nullable
	private FamilyParticle particle;
	@Nullable
	private TextureSpawnArea autoArea;

	public FamilyPreview(PackEditSession session) {
		this.session = session;
	}

	public void request(@Nullable Item item, @Nullable FamilyParticle particle) {
		if (item == null || particle == null) {
			this.reset(State.EMPTY);
			this.signature = null;
			return;
		}

		String signature = "%s|%s".formatted(BuiltInRegistries.ITEM.getKey(item), particle.encode());
		if (signature.equals(this.signature)) {
			return;
		}
		this.signature = signature;
		this.reset(State.LOADING);
		this.particle = particle;

		ParticleConfig config = this.resolveConfig(particle);
		if (config == null) {
			this.state = State.READY;
			this.problemKey = "editor.family.preview.no_particle";
			return;
		}

		int requestGeneration = this.generation;
		PaletteTextures palette = config.getPalette();
		BucketItem bucket = palette == null || !palette.canGenerate() ? null : ItemRenderingManager.resolveBucket(item, palette.getPaletteFrom());
		ItemRendering.renderItems(List.of(ItemStackUtils.create(item)), (images) -> {
			RenderedItemImage image = images == null || images.isEmpty() ? null : images.get(0);
			if (image == null || bucket == null) {
				Minecraft.getInstance().execute(() -> this.onRendered(requestGeneration, item, particle, config, image, null));
				return;
			}
			ItemRendering.renderFluidsIntoImages(List.of(bucket), (fluids) -> {
				RenderedFluidImage fluid = fluids == null || fluids.isEmpty() ? null : fluids.get(0);
				Minecraft.getInstance().execute(() -> this.onRendered(requestGeneration, item, particle, config, image, fluid));
			});
		});
	}

	@Nullable
	private ParticleConfig resolveConfig(FamilyParticle particle) {
		ParticleConfig parent = EditorFamiliesIndex.findParticleConfig(this.session, particle.getCopyVisualFrom());
		if (particle.getCopyVisualFrom() != null && parent == null) {
			return null;
		}
		return particle.resolve(parent);
	}

	private void onRendered(int requestGeneration, Item item, FamilyParticle particle, ParticleConfig config, @Nullable RenderedItemImage image, @Nullable RenderedFluidImage fluid) {
		if (requestGeneration != this.generation) {
			return;
		}
		if (image == null) {
			this.state = State.FAILED;
			return;
		}

		PaletteTextures palette = config.getPalette();
		RenderedItemImage colorSource = fluid != null ? fluid : image;
		this.colorSource = colorSource;
		this.recolorDisabled = palette == null || !palette.canGenerate();

		List<ITexture> generated = new ArrayList<>();
		List<Integer> colors = new ArrayList<>();
		Set<AtlasSprite> sprites = new HashSet<>();
		if (!this.recolorDisabled) {
			SourceColors sourceColors = NativeImageUtils.clusterColors(colorSource.getColors(), palette.getPaletteMatching());
			for (int i = 0; i < palette.getTemplates().size(); i++) {
				Identifier template = palette.getTemplates().get(i);
				NativeImageAndColor result = this.generateFromTemplate(template, sourceColors, item);
				if (result == null) {
					this.templates.add(new TemplatePair(template, null, null, 0, 0));
					continue;
				}
				NativeImage resultImage = result.image();
				int width = resultImage.getWidth();
				int height = resultImage.getHeight();
				Identifier spriteId = ItemParticles.id("%s/template_%s".formatted(this.name, i));
				NativeImage spriteImage = new NativeImage(width, height, false);
				spriteImage.copyFrom(resultImage);
				sprites.add(AtlasSprite.of(spriteId, spriteImage));
				this.templates.add(new TemplatePair(template, this.register("template_%s".formatted(i), resultImage), spriteId, width, height));
				generated.add(new ColoredAtlasTexture(spriteId, this.atlas.getAtlasId(), colorSource::getColor));
				colors.add(result.averageColor());
			}
		} else {
			if (palette != null) {
				palette.getTemplates().forEach((template) -> this.templates.add(new TemplatePair(template, null, null, 0, 0)));
			}
			colors.addAll(FamilySpawnAreas.getAverageColors(config.getTextures()));
		}

		ParticleSpawnAreaId spawnAreaId = particle.getBasicHolder().getSpawnArea();
		this.usesAutoArea = spawnAreaId.containsAuto();
		if (this.usesAutoArea) {
			List<Integer> areaColors = fluid == null ? colors : colors.stream().map(fluid::getColor).toList();
			this.autoArea = TextureSpawnArea.fromPixels(FamilySpawnAreas.read(image.getColors(), areaColors));
			this.autoAreaEmpty = this.autoArea.isEmpty();
		}
		IParticleSpawnArea area = spawnAreaId.build(this.autoArea);
		this.createAreaTextures(image, area);

		if (sprites.isEmpty()) {
			this.createParticle(item, particle.getBasicHolder(), config, area, generated);
			return;
		}
		sprites.add(AtlasSprite.of(MissingSpriteUtils.getMissingParticle()));
		this.atlas.stitchAndUpdate(sprites, (successful) -> {
			if (requestGeneration != this.generation) {
				return;
			}
			if (!successful) {
				this.state = State.FAILED;
				return;
			}
			this.createParticle(item, particle.getBasicHolder(), config, area, generated);
		});
	}

	@Nullable
	private NativeImageAndColor generateFromTemplate(Identifier template, SourceColors sourceColors, Item item) {
		NativeImage working = this.readWorkingTemplate(template);
		if (working != null) {
			try (working) {
				return NativeImageUtils.generateWithReplace(working, sourceColors, item);
			}
		}
		NativeImage cached = TextureGenerationManager.getTemplate(template);
		return cached == null ? null : NativeImageUtils.generateWithReplace(cached, sourceColors, item);
	}

	@Nullable
	private NativeImage readWorkingTemplate(Identifier template) {
		EditorPackResources resources = this.session.getResources();
		if (resources == null) {
			return null;
		}
		Optional<Resource> resource = resources.getResourceManager().getResource(template.withPrefix(TextureGenerationManager.FAMILY_TEXTURES_PREFIX));
		if (resource.isEmpty()) {
			return null;
		}
		try (InputStream stream = resource.get().open()) {
			return NativeImage.read(stream);
		} catch (IOException e) {
			ItemParticlesClient.LOGGER.warn("Failed to read family template \"{}\":", template, e);
			return null;
		}
	}

	private void createAreaTextures(RenderedItemImage image, IParticleSpawnArea area) {
		Map<Identifier, List<Pixel>> byTexture = new LinkedHashMap<>();
		for (Pixel pixel : image.getColors()) {
			if (pixel.texture() != null) {
				byTexture.computeIfAbsent(ParticleSpawnAreaId.normalizeTexture(pixel.texture()), (key) -> new ArrayList<>()).add(pixel);
			}
		}

		IParticleSpawnArea resolved = area.resolve(byTexture.keySet());
		this.areaEmpty = true;
		int index = 0;
		for (Entry<Identifier, List<Pixel>> entry : byTexture.entrySet()) {
			Identifier texture = entry.getKey();
			List<Pixel> pixels = entry.getValue();
			int width = 0;
			int height = 0;
			for (Pixel pixel : pixels) {
				width = Math.max(width, pixel.x() + 1);
				height = Math.max(height, pixel.y() + 1);
			}
			if (width <= 0 || height <= 0) {
				continue;
			}
			width = height = Mth.smallestEncompassingPowerOfTwo(Math.max(width, height));

			NativeImage textureImage = new NativeImage(width, height, true);
			Set<PixelPos> present = new HashSet<>();
			for (Pixel pixel : pixels) {
				if (pixel.x() >= 0 && pixel.y() >= 0) {
					textureImage.setPixelArgb(pixel.x(), pixel.y(), pixel.color());
					present.add(new PixelPos(pixel.x(), pixel.y()));
				}
			}

			boolean[] mask = new boolean[width * height];
			for (PixelPos pixel : SpawnAreaPixels.getCovered(resolved, texture, present)) {
				mask[pixel.y() * width + pixel.x()] = true;
				this.areaEmpty = false;
			}
			this.areaTextures.add(new AreaTexture(texture, this.register("area_%s".formatted(index++), textureImage), width, height, mask));
		}
	}

	private void createParticle(Item item, FamilyBasicHolder basicHolder, ParticleConfig config, IParticleSpawnArea area, List<ITexture> generated) {
		if (!this.recolorDisabled) {
			config.setTextures(new ArrayList<>(generated));
		}
		config.setPalette(null);
		if (config.getTextures().isEmpty()) {
			this.problemKey = "editor.family.preview.no_textures";
		} else if (this.areaEmpty) {
			this.problemKey = "editor.family.preview.no_area";
		}

		this.particleConfig = config;
		this.holder = basicHolder.toHolder("FamilyPreview", item, ParticleSpawnAreaId.built(area));
		this.state = State.READY;
	}

	private Identifier register(String name, NativeImage image) {
		Identifier id = ItemParticles.id("%s/%s/%s".formatted(this.name, this.generation, name));
		DynamicTextures.register(id, image);
		this.registered.add(id);
		return id;
	}

	private void reset(State state) {
		this.generation++;
		this.registered.forEach(DynamicTextures::release);
		this.registered.clear();
		this.templates.clear();
		this.areaTextures.clear();
		this.autoArea = null;
		this.colorSource = null;
		this.particleConfig = null;
		this.holder = null;
		this.problemKey = null;
		this.recolorDisabled = false;
		this.usesAutoArea = false;
		this.autoAreaEmpty = false;
		this.areaEmpty = false;
		this.state = state;
	}

	public int getItemColor() {
		return this.colorSource == null ? -1 : this.colorSource.getColor(-1);
	}

	public void close() {
		this.reset(State.EMPTY);
		this.signature = null;
		//? if >=26.4 {
		/*this.atlas.close();
		*///?} else {
		Minecraft.getInstance().getTextureManager().release(this.atlas.getAtlasId());
		//?}
	}

	public enum State {
		EMPTY,
		LOADING,
		READY,
		FAILED
	}

	public record TemplatePair(Identifier template, @Nullable Identifier generated, @Nullable Identifier sprite, int width, int height) {

	}

	public record AreaTexture(Identifier texture, Identifier image, int width, int height, boolean[] mask) {

	}
}
