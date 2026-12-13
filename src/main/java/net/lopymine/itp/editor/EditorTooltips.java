package net.lopymine.itp.editor;

import java.util.*;
import net.lopymine.itp.ItemParticles;
import net.minecraft.network.chat.Component;

public class EditorTooltips {

	private static boolean ENABLED = true;

	@SuppressWarnings("all")
	public static boolean isEnabled() {
		return ENABLED;
	}

	public static void toggle() {
		ENABLED = !ENABLED;
	}

	public static Component getToggleText() {
		return ItemParticles.text(ENABLED ? "editor.config.tooltips.on" : "editor.config.tooltips.off");
	}

	public static List<Component> of(Component... lines) {
		return List.of(lines);
	}

	public static List<Component> ofKeys(String... keys) {
		List<Component> lines = new ArrayList<>();
		for (String key : keys) {
			lines.add(ItemParticles.text(key));
		}
		return lines;
	}
}
