package net.lopymine.itp.element.spawner;

import net.minecraft.world.item.ItemStack;

public record SpawnContext(ItemStack stack, SpawnCategory category, double impulseX, double impulseY, double impulseZ, boolean preview) {

	public SpawnContext(ItemStack stack, SpawnCategory category, double impulseX, double impulseY, double impulseZ) {
		this(stack, category, impulseX, impulseY, impulseZ, false);
	}

	public static SpawnContext preview(ItemStack stack, SpawnCategory category) {
		return new SpawnContext(stack, category, 0.0D, 0.0D, 0.0D, true);
	}
}
