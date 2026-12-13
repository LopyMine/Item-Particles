package net.lopymine.itp.atlas;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

//? if >=26.4 {
/*import java.util.concurrent.ConcurrentHashMap;
*///?}

public class OtherAtlasManager {

	private static final String ATLAS_PREFIX = "textures/atlas/";
	private static final String ATLAS_SUFFIX = ".png";
	//? if >=26.4 {
	/*private static final Map<Identifier, TextureAtlas> MOD_ATLASES = new ConcurrentHashMap<>();
	*///?}

	public static TextureAtlas createAtlas(Identifier id) {
		TextureAtlas atlas = createNotRegisteredAtlas(id);
		//? if >=26.4 {
		/*MOD_ATLASES.put(id, atlas);
		*///?} else {
		Minecraft.getInstance().getTextureManager().register(id, atlas);
		//?}
		return atlas;
	}

	public static TextureAtlas createNotRegisteredAtlas(Identifier id) {
		//? if >=26.4 {
		/*return new TextureAtlas(Minecraft.getInstance().getTextureManager(), id);
		*///?} else {
		return new TextureAtlas(id);
		//?}
	}

	public static void registerAtlas(TextureAtlas atlas) {
		//? if >=26.4 {
		/*MOD_ATLASES.put(atlas.location(), atlas);
		try {
			Minecraft.getInstance().getTextureManager().registerProvider(atlas.location(), new ExternalTextureProvider(atlas.getTexture()));
		} catch (IllegalStateException ignored) {
		}
		*///?} else {
		Minecraft.getInstance().getTextureManager().register(atlas.location(), atlas);
		//?}
	}

	public static void replaceAtlas(@Nullable TextureAtlas previous, TextureAtlas atlas) {
		//? if >=26.4 {
		/*if (previous != null && previous != atlas) {
			previous.close();
		}
		*///?}
		registerAtlas(atlas);
	}

	public static void releaseAtlas(TextureAtlas atlas) {
		//? if >=26.4 {
		/*MOD_ATLASES.remove(atlas.location(), atlas);
		atlas.close();
		*///?} else {
		Minecraft.getInstance().getTextureManager().release(atlas.location());
		//?}
	}

	public static void closeAtlas(TextureAtlas atlas) {
		//? if >=26.4 {
		/*MOD_ATLASES.remove(atlas.location(), atlas);
		*///?}
		atlas.close();
	}

	public static TextureAtlasSprite getSprite(Identifier sprite, Identifier atlas, TextureAtlasSprite missingSprite) {
		try {
			TextureAtlas textureAtlas = getAtlas(atlas);
			return textureAtlas == null ? missingSprite : textureAtlas.getSprite(sprite);
		} catch (Exception e) {
			return missingSprite;
		}
	}

	@Nullable
	public static TextureAtlas getAtlas(Identifier atlas) {
		//? if >=1.21.9 {
		try {
			return Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(atlas);
		} catch (Exception ignored) {
		}
		//?}

		//? if >=26.4 {
		/*Identifier texture = atlas.withPrefix(ATLAS_PREFIX).withSuffix(ATLAS_SUFFIX);
		for (TextureAtlas registered : getRegisteredAtlases().values()) {
			if (isLocatedAt(registered, atlas) || isLocatedAt(registered, texture)) {
				return registered;
			}
		}
		return null;
		*///?} else {
		Map<Identifier, AbstractTexture> textures = Minecraft.getInstance().getTextureManager().byPath;
		if (textures.get(atlas.withPrefix(ATLAS_PREFIX).withSuffix(ATLAS_SUFFIX)) instanceof TextureAtlas textureAtlas) {
			return textureAtlas;
		}
		return textures.get(atlas) instanceof TextureAtlas textureAtlas ? textureAtlas : null;
		//?}
	}

	public static Map<Identifier, TextureAtlas> getRegisteredAtlases() {
		Map<Identifier, TextureAtlas> atlases = new TreeMap<>();
		//? if >=26.4 {
		/*Minecraft.getInstance().getAtlasManager().forEach(atlases::put);
		MOD_ATLASES.forEach((id, atlas) -> atlases.putIfAbsent(toAtlasId(id), atlas));
		*///?} else {
		for (Map.Entry<Identifier, AbstractTexture> entry : new ArrayList<>(Minecraft.getInstance().getTextureManager().byPath.entrySet())) {
			if (entry.getValue() instanceof TextureAtlas atlas) {
				atlases.put(toAtlasId(entry.getKey()), atlas);
			}
		}
		//?}
		return atlases;
	}

	//? if >=26.4 {
	/*private static boolean isLocatedAt(TextureAtlas atlas, Identifier location) {
		return atlas.location().equals(location);
	}
	*///?}

	private static Identifier toAtlasId(Identifier location) {
		String path = location.getPath();
		if (!path.startsWith(ATLAS_PREFIX) || !path.endsWith(ATLAS_SUFFIX)) {
			return location;
		}
		return location.withPath(path.substring(ATLAS_PREFIX.length(), path.length() - ATLAS_SUFFIX.length()));
	}

}
