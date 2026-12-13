package net.lopymine.itp.editor.family;

import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.client.ItemParticlesClient;
import net.lopymine.itp.config.particle.*;
import net.lopymine.itp.editor.*;
import net.lopymine.itp.editor.PackEditSession;
import net.lopymine.itp.editor.family.FamilyPreview.State;
import net.lopymine.itp.editor.preview.*;
import net.lopymine.itp.editor.widget.EditorScreen;
import net.lopymine.itp.family.*;
import net.lopymine.itp.utils.ItemStackUtils;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.ScreenUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class FamilyBaseScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	private final PackEditSession session;
	private final Item item;
	private final Consumer<List<ParticleConfig>> onBase;
	private final Runnable onScratch;
	private final List<FamilyPreview> previews = new ArrayList<>();
	private final ItemPreview livePreview = new ItemPreview();
	private final List<ParticleConfig> shownConfigs = new ArrayList<>();

	private Button baseButton;
	private List<FormattedCharSequence> lines = List.of();
	private int titleY;
	private int previewX;
	private int previewY;
	private int previewSize;
	private int textX;
	private int textY;
	private boolean exporting;

	public FamilyBaseScreen(@Nullable Screen parent, PackEditSession session, Item item, Consumer<List<ParticleConfig>> onBase, Runnable onScratch) {
		super(ItemParticles.text("editor.family_base.title"));
		this.parent = parent;
		this.session = session;
		this.item = item;
		this.onBase = onBase;
		this.onScratch = onScratch;

		FamilyParticleConfig family = FamilyParticlesManager.findFamily(item);
		if (family == null) {
			return;
		}
		for (FamilyParticle particle : family.getParticles()) {
			FamilyPreview preview = new FamilyPreview(session);
			preview.request(item, particle);
			this.previews.add(preview);
		}
	}

	@Override
	protected void init() {
		int previewSize = 160;
		int textWidth = EditorStyle.MENU_BUTTON_WIDTH;
		int gap = EditorStyle.SECTION_GAP;

		this.lines = this.font.split(ItemParticles.text("editor.family_base.message"), textWidth);
		int textHeight = this.lines.size() * (this.font.lineHeight + 1);
		int previewHeight = previewSize + EditorStyle.ROW_GAP + EditorStyle.BUTTON_HEIGHT;
		int bodyHeight = Math.max(previewHeight, textHeight);
		int groupWidth = previewSize + gap + textWidth;
		int buttonsHeight = EditorStyle.BUTTON_HEIGHT * 2 + EditorStyle.ROW_GAP;
		int left = (this.width - groupWidth) / 2;
		int top = (this.height - bodyHeight - EditorStyle.SECTION_GAP - buttonsHeight) / 2;
		this.titleY = top - EditorStyle.SECTION_GAP - this.font.lineHeight;

		this.previewSize = previewSize;
		this.previewX = left;
		this.previewY = top + (bodyHeight - previewHeight) / 2;
		this.textX = left + previewSize + gap;
		this.textY = top + (bodyHeight - textHeight) / 2;
		this.livePreview.setArea(this.previewX, this.previewY, previewSize, previewSize);
		this.registerPreview(this.livePreview);
		this.addPreviewControls(this.livePreview, this.previewX, this.previewY + previewSize + EditorStyle.ROW_GAP, previewSize);

		int buttonY = top + bodyHeight + EditorStyle.SECTION_GAP;
		this.baseButton = this.addButtonRow(left, buttonY, groupWidth,
				Button.builder(ItemParticles.text("editor.family_base.base"), (button) -> this.useAsBase()),
				Button.builder(ItemParticles.text("editor.family_base.scratch"), (button) -> this.startFromScratch())
		).get(0);
		this.addButtonRow(left, nextRow(buttonY), groupWidth, Button.builder(CommonComponents.GUI_BACK, (button) -> this.onClose()));

		this.addReturnToGameButton();
	}

	private boolean isReady() {
		boolean hasParticles = false;
		for (FamilyPreview preview : this.previews) {
			if (preview.getState() == State.LOADING) {
				return false;
			}
			hasParticles |= preview.getParticleConfig() != null;
		}
		return hasParticles;
	}

	private void useAsBase() {
		if (this.exporting || !this.isReady()) {
			return;
		}
		this.exporting = true;

		List<ParticleConfig> configs;
		try {
			configs = FamilyParticlesExporter.export(this.session, this.item, this.previews);
		} catch (IOException e) {
			ItemParticlesClient.LOGGER.error("Failed to export family particles of \"{}\":", this.item, e);
			this.exporting = false;
			return;
		}

		this.session.markDirty();
		this.session.reloadResources().thenRun(() -> Minecraft.getInstance().execute(() -> {
			this.closePreviews();
			this.onBase.accept(configs);
		}));
	}

	private void startFromScratch() {
		this.closePreviews();
		this.onScratch.run();
	}

	private void closePreviews() {
		this.previews.forEach(FamilyPreview::close);
	}

	@Override
	protected void renderPanels(GuiGraphicsExtractor context) {
		BackgroundRenderer.drawTransparencyBackground(context, this.previewX, this.previewY, this.previewSize, this.previewSize, true);
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.baseButton.active = !this.exporting && this.isReady();
		this.renderScreen(context, mouseX, mouseY, deltaTicks);

		this.renderTitle(context, this.titleY);

		int lineY = this.textY;
		for (FormattedCharSequence line : this.lines) {
			context.text(this.font, line, this.textX, lineY, EditorStyle.TEXT_COLOR);
			lineY += this.font.lineHeight + 1;
		}

		this.renderPreview(context, mouseX, mouseY);
	}

	private void renderPreview(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		List<ParticleConfig> configs = new ArrayList<>();
		List<PreviewScene.Source> sources = new ArrayList<>();
		for (FamilyPreview preview : this.previews) {
			ParticleConfig config = preview.getParticleConfig();
			ParticleHolder holder = preview.getHolder();
			if (preview.getState() != State.READY || config == null || holder == null) {
				continue;
			}
			configs.add(config);
			sources.add(new PreviewScene.Source(config, List.of(holder)));
		}
		if (!configs.equals(this.shownConfigs)) {
			this.shownConfigs.clear();
			this.shownConfigs.addAll(configs);
			this.livePreview.getScene().setSources(sources);
		}
		this.livePreview.render(context, ItemStackUtils.create(this.item));
	}

	@Override
	public void onClose() {
		this.closePreviews();
		ScreenUtils.set(this.parent);
	}
}
