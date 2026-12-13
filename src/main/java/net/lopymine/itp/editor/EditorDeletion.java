package net.lopymine.itp.editor;

import java.io.IOException;
import java.nio.file.*;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.client.ItemParticlesClient;
import net.lopymine.itp.editor.screen.MossyConfirmScreen;
import net.lopymine.itp.utils.InputUtils;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;

public class EditorDeletion {

	public static void request(Screen screen, PackEditSession session, EditorConfigEntry entry, String messageKey, Runnable onDeleted) {
		Path file = entry.file();
		if (file == null) {
			return;
		}

		Runnable delete = () -> {
			try {
				Files.deleteIfExists(file);
				ParticlesPackLayout.deleteJson5Sibling(file);
			} catch (IOException e) {
				ItemParticlesClient.LOGGER.error("Failed to delete \"{}\":", file, e);
				return;
			}
			session.markDirty();
			onDeleted.run();
		};

		if (InputUtils.hasControlDown()) {
			delete.run();
			return;
		}

		ScreenUtils.set(new MossyConfirmScreen(
				(confirmed) -> {
					if (confirmed) {
						delete.run();
					}
					ScreenUtils.set(screen);
				},
				ItemParticles.text("editor.delete.title"),
				ItemParticles.text(messageKey).append("\n").append(Component.literal(entry.getFullPath()).withStyle(ChatFormatting.GRAY)),
				ItemParticles.text("editor.delete.confirm"),
				CommonComponents.GUI_CANCEL
		));
	}
}
