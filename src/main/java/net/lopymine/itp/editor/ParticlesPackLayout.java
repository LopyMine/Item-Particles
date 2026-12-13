package net.lopymine.itp.editor;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.atlas.ItemParticlesAtlasManager;
import net.lopymine.itp.element.spawner.ParticleSpawnAreaId;
import net.lopymine.itp.family.FamilyParticlesConfigManager;
import net.lopymine.itp.family.generation.TextureGenerationManager;
import net.lopymine.itp.resourcepack.manager.*;

public class ParticlesPackLayout {

	public static final String FAMILY_TEXTURES_FOLDER_NAME = TextureGenerationManager.FAMILY_TEXTURES_FOLDER_NAME;
	public static final String ATLAS_FILE_NAME = ItemParticlesAtlasManager.FOLDER_ID.getPath();
	public static final String LEGACY_ATLAS_FILE_NAME = ParticlesConfigsManager.LEGACY_FOLDER_NAME;

	public static final List<LegacyFolder> LEGACY_FOLDERS = List.of(
			new LegacyFolder(ParticlesConfigsManager.LEGACY_FOLDER_NAME, ParticlesConfigsManager.FOLDER_NAME),
			new LegacyFolder(FamilyParticlesConfigManager.LEGACY_FOLDER_NAME, FamilyParticlesConfigManager.FOLDER_NAME),
			new LegacyFolder(ParticleSpawnAreaId.FOLDER_NAME, ParticleSpawnAreaId.FOLDER_NAME),
			new LegacyFolder("textures/" + ParticlesConfigsManager.LEGACY_FOLDER_NAME, "textures/" + ParticlesConfigsManager.FOLDER_NAME),
			new LegacyFolder("textures/ifamily", "textures/" + FAMILY_TEXTURES_FOLDER_NAME)
	);

	public static String assetsFolder(String namespace) {
		return "assets/%s".formatted(namespace);
	}

	public static String modFolder(String namespace) {
		return "%s/%s".formatted(assetsFolder(namespace), ItemParticles.MOD_ID);
	}

	public static String particlesFolder(String namespace) {
		return "%s/%s".formatted(modFolder(namespace), ParticlesConfigsManager.FOLDER_NAME);
	}

	public static String familiesFolder(String namespace) {
		return "%s/%s".formatted(modFolder(namespace), FamilyParticlesConfigManager.FOLDER_NAME);
	}

	public static String spawnAreasFolder(String namespace) {
		return "%s/%s".formatted(modFolder(namespace), ParticleSpawnAreaId.FOLDER_NAME);
	}

	public static String particleTexturesFolder(String namespace) {
		return texturesFolder(namespace, ParticlesConfigsManager.FOLDER_NAME);
	}

	public static String familyTexturesFolder(String namespace) {
		return texturesFolder(namespace, FAMILY_TEXTURES_FOLDER_NAME);
	}

	private static String texturesFolder(String namespace, String folderName) {
		return "%s/textures/%s/%s".formatted(assetsFolder(namespace), ItemParticles.MOD_ID, folderName);
	}

	public static boolean isValidConfigPath(String path) {
		if (path.isBlank() || path.startsWith("/") || path.endsWith("/") || path.contains("//")) {
			return false;
		}
		for (char c : path.toCharArray()) {
			if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '/' || c == '.') {
				continue;
			}
			return false;
		}
		return true;
	}

	public static boolean isConfigFile(String path) {
		return path.endsWith(".json") || path.endsWith(".json5");
	}

	public static boolean isConfigFile(Path path) {
		return Files.isRegularFile(path) && isConfigFile(path.getFileName().toString());
	}

	public static boolean isShadowedJson5(Path path) {
		String name = path.getFileName().toString();
		return name.endsWith(AbstractConfigsManager.JSON5_CONFIG_EXTENSION) && Files.isRegularFile(getJsonSibling(path));
	}

	public static String removeConfigExtension(String path) {
		if (path.endsWith(AbstractConfigsManager.JSON5_CONFIG_EXTENSION)) {
			return path.substring(0, path.length() - AbstractConfigsManager.JSON5_CONFIG_EXTENSION.length());
		}
		return path.endsWith(AbstractConfigsManager.CONFIG_EXTENSION) ? path.substring(0, path.length() - AbstractConfigsManager.CONFIG_EXTENSION.length()) : path;
	}

	public static void deleteJson5Sibling(Path jsonFile) throws IOException {
		String name = jsonFile.getFileName().toString();
		if (name.endsWith(AbstractConfigsManager.CONFIG_EXTENSION)) {
			Files.deleteIfExists(jsonFile.resolveSibling(name + "5"));
		}
	}

	private static Path getJsonSibling(Path json5File) {
		String name = json5File.getFileName().toString();
		return json5File.resolveSibling(name.substring(0, name.length() - 1));
	}

	public record LegacyFolder(String legacyPath, String newPath) {

		public String legacyFolder(String namespace) {
			return "%s/%s".formatted(assetsFolder(namespace), this.legacyPath);
		}

		public String newFolder(String namespace) {
			return this.newPath.startsWith("textures/")
					?
					"%s/textures/%s/%s".formatted(assetsFolder(namespace), ItemParticles.MOD_ID, this.newPath.substring("textures/".length()))
					:
					"%s/%s".formatted(modFolder(namespace), this.newPath);
		}
	}
}
