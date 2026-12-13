package net.lopymine.itp.editor;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.element.spawner.*;
import net.lopymine.itp.element.spawner.ParticleSpawnAreaId.Type;
import net.lopymine.itp.texel.ModelTexelScanner;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

//? if >=1.21.4 {
import net.minecraft.client.renderer.item.ItemStackRenderState;
//?}

public class EditorSpawnAreas {

	public static final Identifier FULL = ItemParticles.id("editor/spawn_area/full");
	public static final Identifier AUTO = ItemParticles.id("editor/spawn_area/auto");

	public static boolean isVirtual(Identifier choice) {
		return FULL.equals(choice) || AUTO.equals(choice);
	}

	public static ParticleSpawnAreaId fromChoice(Identifier choice) {
		if (FULL.equals(choice)) {
			return ParticleSpawnAreaId.full();
		}
		if (AUTO.equals(choice)) {
			return ParticleSpawnAreaId.auto();
		}
		return ParticleSpawnAreaId.mask(choice, null);
	}

	@Nullable
	public static Identifier toChoice(ParticleSpawnAreaId area) {
		return switch (area.getType()) {
			case FULL -> FULL;
			case AUTO -> AUTO;
			case MASK -> area.getMask();
			default -> null;
		};
	}

	public static boolean isTextureEntry(ParticleSpawnAreaId area) {
		return area.getFallback() == null && (area.getType() == Type.FULL || area.getType() == Type.MASK);
	}

	public static List<Identifier> getModelTextures(Item item) {
		Set<Identifier> textures = new LinkedHashSet<>();
		Minecraft minecraft = Minecraft.getInstance();
		ItemStack stack = item.getDefaultInstance();
		for (ItemDisplayContext context : ItemDisplayContext.values()) {
			//? if >=1.21.4 {
			ItemStackRenderState state = new ItemStackRenderState();
			minecraft.getItemModelResolver().updateForTopItem(state, stack, context, minecraft.level, null, 0);
			ModelTexelScanner.visitPixels(state, new PoseStack(), (texture, x, y, argb, position, faceCenters) -> {
			//?} else {
			/*ModelTexelScanner.visitPixels(stack, context, new PoseStack(), null, 0, (texture, x, y, argb, position, faceCenters) -> {
			*///?}
				if (texture != null) {
					textures.add(ParticleSpawnAreaId.normalizeTexture(texture));
				}
			});
		}
		return new ArrayList<>(textures);
	}
}
