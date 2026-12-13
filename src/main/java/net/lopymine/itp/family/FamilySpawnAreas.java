package net.lopymine.itp.family;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.*;
import lombok.experimental.ExtensionMethod;
import net.lopymine.itp.atlas.ItemParticlesAtlasManager;
import net.lopymine.itp.element.spawner.AdvancedSpawnPos;
import net.lopymine.itp.element.texture.*;
import net.lopymine.itp.extension.NativeImageExtension;
import net.lopymine.itp.mixin.SpriteContentsAccessor;
import net.lopymine.itp.utils.ArgbUtils2;
import net.lopymine.itp.utils.iac.RenderedItemImage.Pixel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.jetbrains.annotations.Nullable;

@ExtensionMethod(NativeImageExtension.class)
public class FamilySpawnAreas {

	public static List<AdvancedSpawnPos> read(List<Pixel> pixels, List<Integer> colors) {
		int maxDistance = 70;
		List<AdvancedSpawnPos> positions = new ArrayList<>();
		for (Pixel pixel : pixels) {
			if (pixel.texture() == null || ArgbUtils2.getAlpha(pixel.color()) == 0) {
				continue;
			}
			if (colors.isEmpty() || matchesAny(pixel.color(), colors, maxDistance)) {
				positions.add(new AdvancedSpawnPos(pixel.texture(), pixel.x(), pixel.y()));
			}
		}
		return positions;
	}

	private static boolean matchesAny(int color, List<Integer> colors, int maxDistance) {
		for (Integer candidate : colors) {
			if (ArgbUtils2.colorDistanceSquared(candidate, color) <= maxDistance * maxDistance) {
				return true;
			}
		}
		return false;
	}

	public static List<Integer> getAverageColors(List<ITexture> textures) {
		List<Integer> colors = new ArrayList<>();
		for (ITexture texture : textures) {
			NativeImage image = getImage(texture);
			if (image == null) {
				continue;
			}
			Integer color = getAverageColor(image);
			if (color != null) {
				colors.add(color);
			}
		}
		return colors;
	}

	@Nullable
	private static NativeImage getImage(ITexture texture) {
		if (!(texture instanceof AtlasTexture atlasTexture)) {
			return null;
		}
		TextureAtlasSprite sprite = ItemParticlesAtlasManager.getInstance().getSprite(atlasTexture.getSprite(), atlasTexture.getAtlas());
		return sprite == null ? null : ((SpriteContentsAccessor) sprite.contents()).mossy$getOriginalImage();
	}

	@Nullable
	private static Integer getAverageColor(NativeImage image) {
		long red = 0;
		long green = 0;
		long blue = 0;
		int count = 0;
		for (int x = 0; x < image.getWidth(); x++) {
			for (int y = 0; y < image.getHeight(); y++) {
				int color = image.getPixelArgb(x, y);
				if (ArgbUtils2.getAlpha(color) == 0) {
					continue;
				}
				red += ArgbUtils2.getRed(color);
				green += ArgbUtils2.getGreen(color);
				blue += ArgbUtils2.getBlue(color);
				count++;
			}
		}
		if (count == 0) {
			return null;
		}
		return ArgbUtils2.getArgb(255, (int) (red / count), (int) (green / count), (int) (blue / count));
	}
}
