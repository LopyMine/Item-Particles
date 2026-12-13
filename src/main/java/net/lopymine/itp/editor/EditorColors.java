package net.lopymine.itp.editor;

import java.util.*;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.config.particle.ParticleHolder;
import net.lopymine.itp.editor.nbt.EditorSamples;
import net.lopymine.itp.utils.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.*;
import net.minecraft.world.item.ItemStack;

public class EditorColors {

	public static List<Component> getNbtColorsTooltip(ParticleHolder holder, boolean list) {
		List<Component> tooltip = new ArrayList<>();
		tooltip.add(ItemParticles.text(list ? "editor.color.nbt_list.description" : "editor.color.nbt.description").withStyle(ChatFormatting.GRAY));
		tooltip.add(ItemParticles.text("editor.color.nbt.sources").withStyle(ChatFormatting.DARK_GRAY));

		ItemStack sample = EditorSamples.get(holder);
		ItemStack stack = sample != null ? sample : EditorItems.getHolderDisplayStack(holder);
		if (stack.isEmpty()) {
			tooltip.add(ItemParticles.text("editor.color.nbt.no_item").withStyle(ChatFormatting.GRAY));
			return tooltip;
		}

		tooltip.add(ItemParticles.text("editor.color.nbt.item", stack.getHoverName()).withStyle(ChatFormatting.YELLOW));
		Integer[] colors = NbtUtils.getColorsFromStack(stack).orElse(new Integer[0]);
		if (colors.length == 0) {
			tooltip.add(ItemParticles.text("editor.color.nbt.none").withStyle(ChatFormatting.RED));
			return tooltip;
		}

		int maxColors = 8;
		if (list) {
			tooltip.add(ItemParticles.text("editor.color.nbt.random_of", colors.length).withStyle(ChatFormatting.GRAY));
			Arrays.stream(colors).limit(maxColors).forEach((color) -> tooltip.add(Component.literal("  ").append(getSwatch(color))));
			if (colors.length > maxColors) {
				tooltip.add(Component.literal("  …").withStyle(ChatFormatting.DARK_GRAY));
			}
			return tooltip;
		}

		if (colors.length > 1) {
			MutableComponent mixed = ItemParticles.text("editor.color.nbt.mixed", colors.length).withStyle(ChatFormatting.GRAY).append(" ");
			Arrays.stream(colors).limit(maxColors).forEach((color) -> mixed.append(getSquare(color)));
			tooltip.add(mixed);
		}
		tooltip.add(ItemParticles.text("editor.color.nbt.result").withStyle(ChatFormatting.GRAY).append(" ").append(getSwatch(ArgbUtils2.mix(colors))));
		return tooltip;
	}

	private static Component getSquare(int color) {
		return Component.literal("■").withStyle(Style.EMPTY.withColor(TextColor.fromRgb(color & 0xFFFFFF)));
	}

	private static Component getSwatch(int color) {
		return Component.empty()
				.append(getSquare(color))
				.append(Component.literal(" #%06X".formatted(color & 0xFFFFFF)).withStyle(ChatFormatting.WHITE));
	}
}
