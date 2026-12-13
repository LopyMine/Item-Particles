package net.lopymine.itp.editor.screen;

import java.util.*;
import java.util.function.*;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.editor.*;
import net.lopymine.itp.element.spawner.ParticleSpawnAreaId;
import net.lopymine.itp.editor.widget.GuiSpriteDrawer;
import net.lopymine.itp.utils.ItemStackUtils;
import net.lopymine.mossylib.utils.DrawUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

public class SpriteGridWidget extends SelectionGridWidget<SpriteGridWidget.SpriteChoice> {

	private final Function<SpriteChoice, TextureAtlasSprite> sprites;
	private final Function<SpriteChoice, Identifier> textures;

	public SpriteGridWidget(int x, int y, int width, int height, Function<SpriteChoice, TextureAtlasSprite> sprites, Function<SpriteChoice, Identifier> textures, Consumer<SpriteChoice> onSelect) {
		super(x, y, width, height, (choice) -> false, onSelect);
		this.sprites = sprites;
		this.textures = textures;
	}

	@Override
	protected void renderEntry(GuiGraphicsExtractor context, SpriteChoice choice, int x, int y) {
		int size = 16;
		if (EditorSpriteSources.isSpawnArea(choice.atlas())) {
			boolean auto = choice.sprite().equals(EditorSpawnAreas.AUTO);
			boolean full = choice.sprite().equals(EditorSpawnAreas.FULL);
			int backgroundColor = auto ? 0xFF62B4CE : full ? EditorStyle.ACCENT_COLOR : 0xFFC6C6C6;
			context.fill(x, y, x + size, y + size, backgroundColor);
			if (auto) {
				context.item(ItemStackUtils.create(Items.OAK_LEAVES), x, y);
				return;
			}
			if (full) {
				context.item(ItemStackUtils.create(Items.DIAMOND_SWORD), x, y);
				return;
			}
			DrawUtils.drawTexture(context, this.textures.apply(choice), x, y, 0, 0, size, size, size, size);
			return;
		}
		if (EditorSpriteSources.isFamilyTemplates(choice.atlas())) {
			DrawUtils.drawTexture(context, this.textures.apply(choice), x, y, 0, 0, size, size, size, size);
			return;
		}
		TextureAtlasSprite sprite = this.sprites.apply(choice);
		if (sprite == null) {
			DrawUtils.drawTexture(context, MissingTextureAtlasSprite.getLocation(), x, y, 0, 0, size, size, size, size);
			return;
		}
		GuiSpriteDrawer.drawParticleSprite(context, sprite, x, y, size, size, -1);
	}

	@Override
	protected void finishEntriesRendering() {
		GuiSpriteDrawer.endDrawing();
	}

	@Override
	protected List<Component> getEntryTooltip(SpriteChoice choice) {
		List<Component> tooltip = new ArrayList<>();
		if (EditorSpriteSources.isSpawnArea(choice.atlas())) {
			ParticleSpawnAreaId spawnArea = EditorSpawnAreas.fromChoice(choice.sprite());
			if (choice.sprite().equals(EditorSpawnAreas.FULL)) {
				tooltip.add(ItemParticles.text("editor.spawn_areas.full"));
				tooltip.add(Component.literal(spawnArea.asString()).withStyle(ChatFormatting.DARK_GRAY));
				tooltip.add(ItemParticles.text("editor.spawn_areas.full.description").withStyle(ChatFormatting.GRAY));
				return tooltip;
			}
			if (choice.sprite().equals(EditorSpawnAreas.AUTO)) {
				tooltip.add(ItemParticles.text("editor.spawn_areas.auto"));
				tooltip.add(Component.literal(spawnArea.asString()).withStyle(ChatFormatting.DARK_GRAY));
				tooltip.add(ItemParticles.text("editor.spawn_areas.auto.description").withStyle(ChatFormatting.GRAY));
				return tooltip;
			}
			tooltip.add(Component.literal(spawnArea.asString()));
			tooltip.add(ItemParticles.text("editor.spawn_areas.mask.description").withStyle(ChatFormatting.GRAY));
			return tooltip;
		}
		if (EditorSpriteSources.isFamilyTemplates(choice.atlas())) {
			tooltip.add(Component.literal(choice.sprite().toString()));
			tooltip.add(ItemParticles.text("editor.family.templates.description").withStyle(ChatFormatting.GRAY));
			return tooltip;
		}
		tooltip.add(Component.literal(choice.sprite().toString()));
		tooltip.add(ItemParticles.text("editor.sprites.atlas", choice.atlas().toString()).withStyle(ChatFormatting.GRAY));

		TextureAtlasSprite sprite = this.sprites.apply(choice);
		if (sprite != null) {
			tooltip.add(ItemParticles.text("editor.sprites.size", sprite.contents().width(), sprite.contents().height()).withStyle(ChatFormatting.GRAY));
		}
		return tooltip;
	}

	@Override
	protected Component getEmptyText() {
		return ItemParticles.text("editor.sprites.empty");
	}

	public record SpriteChoice(Identifier sprite, Identifier atlas) {

		public static int compare(SpriteChoice first, SpriteChoice second) {
			int firstRank = getRank(first.sprite());
			int secondRank = getRank(second.sprite());
			if (firstRank != secondRank) {
				return Integer.compare(firstRank, secondRank);
			}
			int result = compareNatural(first.sprite().toString(), second.sprite().toString());
			return result != 0 ? result : first.atlas().compareTo(second.atlas());
		}

		private static int getRank(Identifier sprite) {
			if (sprite.equals(EditorSpawnAreas.AUTO)) {
				return 0;
			}
			return sprite.equals(EditorSpawnAreas.FULL) ? 1 : 2;
		}

		@Nullable
		public static SpriteChoice of(@Nullable Identifier sprite, @Nullable Identifier atlas) {
			return sprite == null || atlas == null ? null : new SpriteChoice(sprite, atlas);
		}

		private static int compareNatural(String first, String second) {
			int i = 0;
			int j = 0;
			while (i < first.length() && j < second.length()) {
				char a = first.charAt(i);
				char b = second.charAt(j);
				if (Character.isDigit(a) && Character.isDigit(b)) {
					int startA = i;
					int startB = j;
					while (i < first.length() && Character.isDigit(first.charAt(i))) {
						i++;
					}
					while (j < second.length() && Character.isDigit(second.charAt(j))) {
						j++;
					}
					String numberA = first.substring(startA, i).replaceFirst("^0+(?=\\d)", "");
					String numberB = second.substring(startB, j).replaceFirst("^0+(?=\\d)", "");
					int result = numberA.length() != numberB.length() ? Integer.compare(numberA.length(), numberB.length()) : numberA.compareTo(numberB);
					if (result != 0) {
						return result;
					}
					continue;
				}
				if (a != b) {
					return Character.compare(a, b);
				}
				i++;
				j++;
			}
			return Integer.compare(first.length() - i, second.length() - j);
		}
	}
}
