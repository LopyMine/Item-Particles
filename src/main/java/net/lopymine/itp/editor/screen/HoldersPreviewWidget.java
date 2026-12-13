package net.lopymine.itp.editor.screen;

import java.util.*;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.config.particle.*;
import net.lopymine.itp.editor.EditorItems;
import net.lopymine.itp.editor.EditorStyle;
import net.lopymine.itp.editor.widget.*;
import net.lopymine.itp.yacl.screen.CursorTooltipPositioner;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class HoldersPreviewWidget extends ClippedPanelWidget {

	private static final int CELL_SIZE = 32;

	private final List<PreviewItem> previewItems = new ArrayList<>();

	@Nullable
	private ParticleConfig config;
	@Nullable
	private PreviewItem hoveredItem;
	private String query = "";

	public HoldersPreviewWidget(int x, int y, int width, int height) {
		super(x, y, width, height);
	}

	public void setQuery(String query) {
		this.query = query.trim().toLowerCase(Locale.ROOT);
		this.setConfig(this.config);
	}

	public void setConfig(@Nullable ParticleConfig config) {
		this.config = config;
		this.previewItems.clear();
		this.resetClip();
		this.hoveredItem = null;

		if (config == null) {
			return;
		}

		List<ParticleHolder> holders = new ArrayList<>();
		for (ParticleHolder holder : config.getHolders()) {
			if (this.matches(holder)) {
				holders.add(holder);
			}
		}
		holders.sort(Comparator.comparing(ParticleHolder::getName));

		int columns = Math.max(1, (this.getWidth() - 8) / CELL_SIZE);
		for (int i = 0; i < holders.size(); i++) {
			ParticleHolder holder = holders.get(i);
			int x = 4 + i % columns * CELL_SIZE;
			int y = 4 + i / columns * CELL_SIZE;
			this.previewItems.add(new PreviewItem(holder, x, y));
		}
	}

	private boolean matches(ParticleHolder holder) {
		if (this.query.isEmpty()) {
			return true;
		}
		String target = holder.getItemOrTag().map((cachedItem) -> cachedItem.getId().toString(), (tag) -> "#" + tag);
		ItemStack stack = EditorItems.getHolderDisplayStack(holder);
		return target.toLowerCase(Locale.ROOT).contains(this.query)
				|| holder.getName().toLowerCase(Locale.ROOT).contains(this.query)
				|| !stack.isEmpty() && stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(this.query);
	}

	//? if >=26.4 {
	/*@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context) {
		int mouseX = context.mouseX();
		int mouseY = context.mouseY();
		super.extractWidgetRenderState(context);
	*///?} else {
	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		super.extractWidgetRenderState(context, mouseX, mouseY, deltaTicks);
	//?}

		context.enableScissor(this.getX() + 2, this.getY() + 2, this.getX() + this.getWidth() - 2, this.getY() + this.getHeight() - 2);

		int slotPadding = 2;
		PreviewItem hovered = null;
		for (PreviewItem previewItem : this.previewItems) {
			int x = (int) previewItem.screenX(this) - 8;
			int y = (int) previewItem.screenY(this) - 8;
			if (y + 16 < this.getY() || y > this.getY() + this.getHeight()) {
				continue;
			}

			boolean slotHovered = this.isHovered() && mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16;
			if (slotHovered) {
				hovered = previewItem;
				context.fill(x - slotPadding, y - slotPadding, x + 16 + slotPadding, y + 16 + slotPadding, EditorStyle.SLOT_HOVER_COLOR);
			}

			if (previewItem.stack().isEmpty()) {
				EditorItems.renderUnknown(context, x, y);
			} else {
				context.item(previewItem.stack(), x, y);
			}
		}

		this.hoveredItem = hovered;
		context.disableScissor();

		if (this.previewItems.isEmpty()) {
			Component hint = ItemParticles.text(this.config == null ? "editor.selection.select_hint" : "editor.selection.no_items");
			EditorStyle.drawCenteredLines(context, Minecraft.getInstance().font, hint, this.getX() + this.getWidth() / 2, this.getY() + this.getHeight() / 2, this.getWidth() - SelectionGridWidget.PADDING * 4, EditorStyle.SECONDARY_TEXT_COLOR);
		}

		if (this.hoveredItem != null) {
			CursorTooltipPositioner.render(context, this.getTooltip(this.hoveredItem), mouseX, mouseY);
		}
	}

	private List<Component> getTooltip(PreviewItem previewItem) {
		ParticleHolder holder = previewItem.holder();
		if (previewItem.stack().isEmpty()) {
			return EditorItems.getUnknownTooltip(holder.getItemOrTag());
		}
		String target = holder.getItemOrTag().map((cachedItem) -> cachedItem.getId().toString(), (tag) -> "#" + tag);
		return List.of(
				Component.literal(holder.getName()),
				Component.literal(target).withStyle(ChatFormatting.GRAY)
		);
	}

	@Override
	public int getMaxHeight() {
		int max = 0;
		for (PreviewItem previewItem : this.previewItems) {
			max = Math.max(max, previewItem.y() + CELL_SIZE);
		}
		return max;
	}

	@Override
	public int getMaxWidth() {
		return this.getWidth();
	}

	private record PreviewItem(ParticleHolder holder, int x, int y) {

		private ItemStack stack() {
			return EditorItems.getHolderDisplayStack(this.holder);
		}

		private double screenX(HoldersPreviewWidget panel) {
			return panel.getX() + 2 + panel.getClipX() + this.x + 8;
		}

		private double screenY(HoldersPreviewWidget panel) {
			return panel.getY() + 2 + panel.getClipY() + this.y + 8;
		}
	}
}
