package net.lopymine.itp.editor.family;

import java.util.List;
import net.lopymine.itp.config.particle.*;
import net.lopymine.itp.editor.*;
import net.lopymine.itp.editor.widget.EditorEntries;
import net.lopymine.itp.editor.widget.EditorEntries.Icon;
import net.lopymine.itp.element.texture.ITexture;
import net.lopymine.itp.family.*;
import net.lopymine.itp.family.generation.TextureGenerationManager;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public class FamilyEntries {

	@Nullable
	public static Icon createIcon(PackEditSession session, @Nullable FamilyParticleConfig config) {
		if (config == null) {
			return null;
		}
		for (FamilyParticle particle : config.getParticles()) {
			ParticleConfig resolved = particle.getResolved();
			if (resolved == null) {
				resolved = particle.resolve(EditorFamiliesIndex.findParticleConfig(session, particle.getCopyVisualFrom()));
			}

			PaletteTextures palette = resolved.getPalette();
			if (palette != null && !palette.getTemplates().isEmpty()) {
				Identifier template = palette.getTemplates().get(0).withPrefix(TextureGenerationManager.FAMILY_TEXTURES_PREFIX);
				EditorPackResources resources = session.getResources();
				Identifier texture = resources == null ? template : resources.getWorkingTexture(template);
				return EditorEntries.texture(texture);
			}

			List<ITexture> textures = resolved.getTextures();
			if (!textures.isEmpty()) {
				return EditorEntries.textures(textures);
			}
		}
		return null;
	}
}
