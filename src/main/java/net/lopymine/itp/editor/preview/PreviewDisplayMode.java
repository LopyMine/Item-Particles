package net.lopymine.itp.editor.preview;

import lombok.Getter;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.element.spawner.SpawnCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemDisplayContext;

@Getter
public enum PreviewDisplayMode {

	DROPPED_ITEM("dropped_item", ItemDisplayContext.GROUND, SpawnCategory.DROPPED_ITEM, 20.0F, 30.0F),
	ITEM_FRAME("item_frame", ItemDisplayContext.FIXED, SpawnCategory.ITEM_FRAME, 10.0F, 20.0F),
	THIRD_PERSON("third_person", ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, SpawnCategory.THIRD_PERSON, 15.0F, 150.0F);

	private final String name;
	private final ItemDisplayContext displayContext;
	private final SpawnCategory category;
	private final float defaultPitch;
	private final float defaultYaw;

	PreviewDisplayMode(String name, ItemDisplayContext displayContext, SpawnCategory category, float defaultPitch, float defaultYaw) {
		this.name = name;
		this.displayContext = displayContext;
		this.category = category;
		this.defaultPitch = defaultPitch;
		this.defaultYaw = defaultYaw;
	}

	public Component getTitle() {
		return ItemParticles.text("editor.preview.mode.%s".formatted(this.name));
	}

	public PreviewDisplayMode next() {
		PreviewDisplayMode[] values = values();
		return values[(this.ordinal() + 1) % values.length];
	}
}
