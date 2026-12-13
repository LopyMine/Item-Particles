package net.lopymine.itp.editor.family;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.atlas.ItemParticlesAtlasManager;
import net.lopymine.itp.config.particle.*;
import net.lopymine.itp.editor.*;
import net.lopymine.itp.editor.family.FamilyPreview.*;
import net.lopymine.itp.element.spawner.*;
import net.lopymine.itp.element.spawner.ParticleSpawnAreaId.Type;
import net.lopymine.itp.element.texture.*;
import net.lopymine.itp.extension.NativeImageExtension;
import net.lopymine.itp.family.*;
import net.lopymine.itp.utils.DynamicTextures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

public class FamilyParticlesExporter {

	public static List<ParticleConfig> export(PackEditSession session, Item item, List<FamilyPreview> previews) throws IOException {
		String namespace = session.getNamespace();
		String itemPath = BuiltInRegistries.ITEM.getKey(item).getPath();
		Path texturesFolder = session.getPackFolder().resolve(ParticlesPackLayout.particleTexturesFolder(namespace));
		Path areasFolder = session.getPackFolder().resolve(ParticlesPackLayout.spawnAreasFolder(namespace));

		List<ParticleConfig> configs = new ArrayList<>();
		for (int i = 0; i < previews.size(); i++) {
			FamilyPreview preview = previews.get(i);
			FamilyParticle particle = preview.getParticle();
			ParticleConfig source = preview.getParticleConfig();
			if (particle == null || source == null) {
				continue;
			}

			boolean single = previews.size() == 1;
			String baseName = single ? itemPath : "%s_%s".formatted(itemPath, i);
			String filesPath = single ? itemPath : "%s/%s".formatted(itemPath, i);

			ArrayList<ITexture> textures = new ArrayList<>();
			for (ITexture texture : source.getTextures()) {
				TemplatePair pair = findTemplate(preview, texture);
				if (pair == null || pair.generated() == null) {
					textures.add(texture);
					continue;
				}
				String name = "%s/%s".formatted(filesPath, getTemplateName(pair.template()));
				if (writeTexture(pair.generated(), texturesFolder.resolve(name + ".png"))) {
					textures.add(new AtlasTexture(ItemParticles.id(namespace, name), ItemParticlesAtlasManager.ATLAS_ID));
				}
			}

			ParticleSpawnAreaId autoArea = exportAutoArea(preview, namespace, filesPath, areasFolder);

			FamilyBasicHolder basicHolder = particle.getBasicHolder().copy();
			ParticleSpawnAreaId spawnArea = replaceAuto(basicHolder.getSpawnArea(), autoArea);
			ParticleHolder holder = basicHolder.toHolder(baseName, item, spawnArea);

			ParticleConfig config = source.copy();
			config.setTextures(textures);
			config.setPalette(null);
			config.setCopyVisualFrom(null);
			config.setHolders(new HashSet<>(Set.of(holder)));
			configs.add(EditorConfigsIndex.deepCopy(config));
		}
		return configs;
	}

	@Nullable
	private static TemplatePair findTemplate(FamilyPreview preview, ITexture texture) {
		if (!(texture instanceof AtlasTexture atlasTexture) || !preview.getAtlas().getAtlasId().equals(atlasTexture.getAtlas())) {
			return null;
		}
		for (TemplatePair pair : preview.getTemplates()) {
			if (atlasTexture.getSpriteNotNull().equals(pair.sprite())) {
				return pair;
			}
		}
		return null;
	}

	private static String getTemplateName(Identifier template) {
		String path = template.getPath();
		path = path.substring(path.lastIndexOf('/') + 1);
		return path.endsWith(".png") ? path.substring(0, path.length() - ".png".length()) : path;
	}

	private static boolean writeTexture(Identifier id, Path path) throws IOException {
		NativeImage pixels = DynamicTextures.getPixels(id);
		if (pixels == null) {
			return false;
		}
		Files.createDirectories(path.getParent());
		pixels.writeToFile(path);
		return true;
	}

	@Nullable
	private static ParticleSpawnAreaId exportAutoArea(FamilyPreview preview, String namespace, String filesPath, Path areasFolder) throws IOException {
		TextureSpawnArea autoArea = preview.getAutoArea();
		if (autoArea == null || autoArea.isEmpty()) {
			return null;
		}

		LinkedHashMap<Identifier, ParticleSpawnAreaId> textures = new LinkedHashMap<>();
		for (AreaTexture areaTexture : preview.getAreaTextures()) {
			AdvancedSpawnArea area = autoArea.get(areaTexture.texture());
			if (area == null || area.isEmpty()) {
				continue;
			}
			String name = "%s/%s.png".formatted(filesPath, getMaskFileName(areaTexture.texture()));
			writeMask(area, areaTexture.width(), areaTexture.height(), areasFolder.resolve(name));
			Identifier mask = ItemParticles.id(namespace, "%s/%s/%s".formatted(ItemParticles.MOD_ID, ParticleSpawnAreaId.FOLDER_NAME, name));
			textures.put(areaTexture.texture(), ParticleSpawnAreaId.mask(mask, null));
		}
		return textures.isEmpty() ? null : ParticleSpawnAreaId.textures(textures);
	}

	private static String getMaskFileName(Identifier texture) {
		String path = texture.getPath().replace('/', '_');
		return texture.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) ? path : "%s_%s".formatted(texture.getNamespace(), path);
	}

	private static void writeMask(AdvancedSpawnArea area, int width, int height, Path path) throws IOException {
		Files.createDirectories(path.getParent());
		try (NativeImage image = new NativeImage(width, height, true)) {
			for (IParticleSpawnPos position : area.positions()) {
				if (position.x() >= 0 && position.x() < width && position.y() >= 0 && position.y() < height) {
					NativeImageExtension.setPixelArgb(image, position.x(), position.y(), 0xFFFFFFFF);
				}
			}
			image.writeToFile(path);
		}
	}

	private static ParticleSpawnAreaId replaceAuto(ParticleSpawnAreaId area, @Nullable ParticleSpawnAreaId autoArea) {
		ParticleSpawnAreaId fallback = area.getFallback() == null ? null : replaceAuto(area.getFallback(), autoArea);
		if (area.getType() != Type.AUTO) {
			ParticleSpawnAreaId copy = area.copy();
			copy.setFallback(fallback);
			return copy;
		}
		if (autoArea == null) {
			return fallback == null ? ParticleSpawnAreaId.none() : fallback;
		}
		ParticleSpawnAreaId replaced = autoArea.copy();
		replaced.setFallback(fallback);
		return replaced;
	}
}
