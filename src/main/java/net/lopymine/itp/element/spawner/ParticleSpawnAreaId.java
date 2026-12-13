package net.lopymine.itp.element.spawner;

import com.google.gson.*;
import com.mojang.serialization.*;
import java.util.*;
import java.util.Map.Entry;
import lombok.*;
import net.lopymine.itp.ItemParticles;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

@Getter
@Setter
public class ParticleSpawnAreaId {

	public static final String FOLDER_NAME = "spawn_areas";
	public static final String FULL_KEYWORD = "#full";
	public static final String AUTO_KEYWORD = "#auto";
	public static final String AREA_KEY = "area";
	public static final String FALLBACK_KEY = "fallback";

	public static final Codec<ParticleSpawnAreaId> CODEC = Codec.PASSTHROUGH.comapFlatMap(
			(dynamic) -> decode(dynamic.convert(JsonOps.INSTANCE).getValue()),
			(area) -> new Dynamic<>(JsonOps.INSTANCE, area.encode())
	);

	private Type type;
	@Nullable
	private Identifier mask;
	@Nullable
	private Identifier legacyMask;
	private LinkedHashMap<Identifier, ParticleSpawnAreaId> textures;
	@Nullable
	private ParticleSpawnAreaId fallback;

	private transient boolean initialized;
	private transient boolean prebuilt;
	@Nullable
	private transient IParticleSpawnArea area;

	private ParticleSpawnAreaId(Type type, @Nullable Identifier mask, @Nullable Identifier legacyMask, LinkedHashMap<Identifier, ParticleSpawnAreaId> textures) {
		this.type = type;
		this.mask = mask;
		this.legacyMask = legacyMask;
		this.textures = textures;
	}

	public static ParticleSpawnAreaId none() {
		return new ParticleSpawnAreaId(Type.NONE, null, null, new LinkedHashMap<>());
	}

	public static ParticleSpawnAreaId full() {
		return new ParticleSpawnAreaId(Type.FULL, null, null, new LinkedHashMap<>());
	}

	public static ParticleSpawnAreaId auto() {
		return new ParticleSpawnAreaId(Type.AUTO, null, null, new LinkedHashMap<>());
	}

	public static ParticleSpawnAreaId mask(Identifier mask, @Nullable Identifier legacyMask) {
		return new ParticleSpawnAreaId(Type.MASK, mask, legacyMask, new LinkedHashMap<>());
	}

	public static ParticleSpawnAreaId textures(LinkedHashMap<Identifier, ParticleSpawnAreaId> textures) {
		return new ParticleSpawnAreaId(Type.TEXTURES, null, null, textures);
	}

	public static ParticleSpawnAreaId built(IParticleSpawnArea area) {
		ParticleSpawnAreaId id = none();
		id.setArea(area);
		id.setInitialized(true);
		id.setPrebuilt(true);
		return id;
	}

	public static Identifier maskId(String path) {
		return ItemParticles.id("%s/%s/%s".formatted(ItemParticles.MOD_ID, FOLDER_NAME, path.endsWith(".png") ? path : path + ".png"));
	}

	public static Identifier normalizeTexture(Identifier texture) {
		String path = texture.getPath();
		if (path.endsWith(".png")) {
			path = path.substring(0, path.length() - ".png".length());
		}
		if (path.startsWith("textures/")) {
			path = path.substring("textures/".length());
		}
		return texture.withPath(path);
	}

	public static DataResult<ParticleSpawnAreaId> parse(String value) {
		if (value.isEmpty()) {
			return DataResult.success(none());
		}
		if (FULL_KEYWORD.equalsIgnoreCase(value)) {
			return DataResult.success(full());
		}
		if (AUTO_KEYWORD.equalsIgnoreCase(value)) {
			return DataResult.success(auto());
		}
		if (value.startsWith("#")) {
			return DataResult.error(() -> "Unknown spawn area keyword: " + value);
		}
		String path = value.endsWith(".png") ? value : value + ".png";
		if (value.contains(":")) {
			return Identifier.read(path).map((mask) -> mask(mask, null));
		}
		return DataResult.success(mask(maskId(path), ItemParticles.id("%s/%s".formatted(FOLDER_NAME, path))));
	}

	private static DataResult<ParticleSpawnAreaId> decode(JsonElement json) {
		if (json instanceof JsonPrimitive primitive && primitive.isString()) {
			return parse(primitive.getAsString());
		}
		if (!(json instanceof JsonObject object)) {
			return DataResult.error(() -> "Spawn area must be a string or an object, but found: " + json);
		}
		if (object.has(AREA_KEY)) {
			DataResult<ParticleSpawnAreaId> area = decode(object.get(AREA_KEY));
			if (area.result().isEmpty() || !object.has(FALLBACK_KEY)) {
				return area;
			}
			DataResult<ParticleSpawnAreaId> fallback = decode(object.get(FALLBACK_KEY));
			if (fallback.result().isEmpty()) {
				return fallback;
			}
			ParticleSpawnAreaId result = area.result().get();
			result.setFallback(fallback.result().get());
			return DataResult.success(result);
		}

		LinkedHashMap<Identifier, ParticleSpawnAreaId> textures = new LinkedHashMap<>();
		for (Entry<String, JsonElement> entry : object.entrySet()) {
			DataResult<Identifier> texture = Identifier.read(entry.getKey());
			if (texture.result().isEmpty()) {
				return DataResult.error(() -> "Invalid texture id in spawn area: " + entry.getKey());
			}
			if (!(entry.getValue() instanceof JsonPrimitive primitive) || !primitive.isString()) {
				return DataResult.error(() -> "Spawn area of texture \"%s\" must be a string".formatted(entry.getKey()));
			}
			DataResult<ParticleSpawnAreaId> area = parse(primitive.getAsString());
			if (area.result().isEmpty()) {
				return area;
			}
			ParticleSpawnAreaId value = area.result().get();
			if (value.getType() != Type.FULL && value.getType() != Type.MASK) {
				return DataResult.error(() -> "Spawn area of texture \"%s\" must be \"%s\" or a mask".formatted(entry.getKey(), FULL_KEYWORD));
			}
			textures.put(normalizeTexture(texture.result().get()), value);
		}
		return DataResult.success(textures(textures));
	}

	public JsonElement encode() {
		JsonElement own = this.encodeOwn();
		if (this.fallback == null) {
			return own;
		}
		JsonObject object = new JsonObject();
		object.add(AREA_KEY, own);
		object.add(FALLBACK_KEY, this.fallback.encode());
		return object;
	}

	private JsonElement encodeOwn() {
		if (this.type == Type.TEXTURES) {
			JsonObject object = new JsonObject();
			this.textures.forEach((texture, area) -> object.add(texture.toString(), new JsonPrimitive(area.asString())));
			return object;
		}
		return new JsonPrimitive(this.asString());
	}

	public String asString() {
		return switch (this.type) {
			case NONE, TEXTURES -> "";
			case FULL -> FULL_KEYWORD;
			case AUTO -> AUTO_KEYWORD;
			case MASK -> getMaskName(Objects.requireNonNull(this.mask));
		};
	}

	public static String getMaskName(Identifier mask) {
		String prefix = "%s/%s/".formatted(ItemParticles.MOD_ID, FOLDER_NAME);
		String path = mask.getPath();
		if (mask.getNamespace().equals(ItemParticles.MOD_ID) && path.startsWith(prefix)) {
			return path.substring(prefix.length());
		}
		return mask.toString();
	}

	@Nullable
	public IParticleSpawnArea getArea() {
		if (!this.initialized) {
			this.initialized = true;
			this.area = this.build(null);
		}
		return this.area;
	}

	public void invalidate() {
		if (this.prebuilt) {
			return;
		}
		this.initialized = false;
		this.area = null;
	}

	public IParticleSpawnArea build(@Nullable IParticleSpawnArea autoArea) {
		IParticleSpawnArea primary = this.createPrimary(autoArea);
		if (this.fallback == null) {
			return primary;
		}
		return new FallbackSpawnArea(primary, this.fallback.build(autoArea));
	}

	private IParticleSpawnArea createPrimary(@Nullable IParticleSpawnArea autoArea) {
		return switch (this.type) {
			case NONE -> TextureSpawnArea.EMPTY;
			case FULL -> TextureSpawnArea.FULL;
			case AUTO -> autoArea == null ? TextureSpawnArea.EMPTY : autoArea;
			case MASK -> new TextureSpawnArea(Map.of(), this.readMask(null));
			case TEXTURES -> {
				Map<Identifier, AdvancedSpawnArea> areas = new LinkedHashMap<>();
				this.textures.forEach((texture, area) -> areas.put(texture, area.getType() == Type.FULL ? AdvancedSpawnArea.createFull() : area.readMask(texture)));
				yield new TextureSpawnArea(areas, null);
			}
		};
	}

	private AdvancedSpawnArea readMask(@Nullable Identifier texture) {
		if (this.mask == null) {
			return AdvancedSpawnArea.EMPTY;
		}
		AdvancedSpawnArea area = AdvancedSpawnArea.readFromTexture(texture, this.mask);
		if (area.isEmpty() && this.legacyMask != null) {
			AdvancedSpawnArea legacyArea = AdvancedSpawnArea.readFromTexture(texture, this.legacyMask);
			if (!legacyArea.isEmpty()) {
				return legacyArea;
			}
		}
		return area;
	}

	public boolean containsAuto() {
		return this.type == Type.AUTO || this.fallback != null && this.fallback.containsAuto();
	}

	public ParticleSpawnAreaId copy() {
		LinkedHashMap<Identifier, ParticleSpawnAreaId> textures = new LinkedHashMap<>();
		this.textures.forEach((texture, area) -> textures.put(texture, area.copy()));
		ParticleSpawnAreaId copy = new ParticleSpawnAreaId(this.type, this.mask, this.legacyMask, textures);
		copy.setFallback(this.fallback == null ? null : this.fallback.copy());
		return copy;
	}

	public enum Type {
		NONE,
		FULL,
		AUTO,
		MASK,
		TEXTURES
	}
}
