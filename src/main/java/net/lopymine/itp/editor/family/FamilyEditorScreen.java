package net.lopymine.itp.editor.family;

import java.io.IOException;
import java.util.*;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.client.ItemParticlesClient;
import net.lopymine.itp.config.particle.*;
import net.lopymine.itp.editor.*;
import net.lopymine.itp.editor.family.FamilyCoverage.*;
import net.lopymine.itp.editor.family.FamilyPreview.*;
import net.lopymine.itp.editor.field.*;
import net.lopymine.itp.editor.nbt.EditorSamples;
import net.lopymine.itp.editor.preview.*;
import net.lopymine.itp.editor.screen.*;
import net.lopymine.itp.editor.widget.EditorScreen;
import net.lopymine.itp.family.*;
import net.lopymine.itp.family.generation.TextureGenerationManager;
import net.lopymine.itp.manager.ItemParticleManager.SpawnPoint;
import net.lopymine.itp.utils.*;
import net.lopymine.itp.yacl.screen.CursorTooltipPositioner;
import net.lopymine.mossylib.gui.BackgroundRenderer;
import net.lopymine.mossylib.utils.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;
import net.minecraft.util.*;
import net.minecraft.util.Util;
import net.minecraft.world.item.*;
import org.jetbrains.annotations.Nullable;

public class FamilyEditorScreen extends EditorScreen {

	@Nullable
	private final Screen parent;
	private final EditedFamily edited;
	private final FamilyPreview preview;
	private final ItemPreview livePreview = new ItemPreview();
	private final AreaTexturesView areaView = new AreaTexturesView();
	private long areaGeneration = -1;

	private Tab tab = Tab.COVERAGE;
	private CoverageFilter filter = CoverageFilter.ALL;

	@Nullable
	private FamilyCoverage coverage;
	private List<Result> results = List.of();
	private boolean coverageDirty = true;
	private long lastChangeTime;
	private boolean previewDirty = true;

	@Nullable
	private Item previewItem;
	private int particleIndex;

	private FieldsPanelWidget panelWidget;
	private Button pathButton;
	private Button tooltipsButton;
	@Nullable
	private EditBox coverageSearchWidget;
	@Nullable
	private CoverageGridWidget gridWidget;
	@Nullable
	private Button particleButton;

	@Nullable
	private TemplatesPreviewWidget templatesWidget;
	@Nullable
	private TickRateBox tickRateWidget;
	private int templatesGeneration = -1;
	@Nullable
	private State templatesState;

	private int previewX;
	private int previewY;
	private int previewWidth;
	private int previewHeight;
	private int liveHeight;
	private int bottomY;
	private int bottomHeight;
	private int areaWidth;
	private int templatesX;
	private int templatesWidth;

	private double ticksPerSecond = 20.0D;

	public FamilyEditorScreen(@Nullable Screen parent, EditedFamily edited) {
		super(ItemParticles.text("editor.family.title"));
		this.parent = parent;
		this.edited = edited;
		this.preview = new FamilyPreview(edited.getSession());
	}

	@Override
	protected void init() {
		this.clearTooltips();

		Columns columns = this.getColumns(0.55F, 200, 2);
		int panelX = columns.leftX();
		int panelWidth = columns.leftWidth();
		int rightX = columns.rightX();
		int rightWidth = columns.rightWidth();
		int topRow = columns.top();
		int contentTop = nextRow(topRow);
		int bodyTop = panelTop(contentTop);
		int contentBottom = columns.bottom();
		int firstRow = columns.footerTop();
		int secondRow = nextRow(firstRow);

		this.pathButton = this.addRenderableWidget(Button.builder(Component.literal(this.edited.getShortPath()), (button) -> this.rename())
				.bounds(panelX, topRow, panelWidth, EditorStyle.BUTTON_HEIGHT)
				.build());
		this.withTooltip(this.pathButton, () -> EditorTooltips.of(
				ItemParticles.text(this.edited.isOverride() ? "editor.family.name.override.tooltip" : "editor.family.name.tooltip"),
				Component.literal(this.edited.getPackRelativePath()).withStyle(ChatFormatting.GRAY)
		));

		FieldsPanelWidget previousPanel = this.panelWidget;
		int fieldsTop = panelTop(topRow);
		this.panelWidget = new FieldsPanelWidget(panelX, fieldsTop, panelWidth, contentBottom - fieldsTop);
		if (previousPanel != null) {
			this.panelWidget.copyStateFrom(previousPanel);
		}
		this.addRenderableWidget(this.panelWidget);

		List<Button> tabs = this.addButtonRow(rightX, topRow, rightWidth,
				Button.builder(ItemParticles.text("editor.family.tab.coverage"), (button) -> this.setTab(Tab.COVERAGE)),
				Button.builder(ItemParticles.text("editor.family.tab.preview"), (button) -> this.setTab(Tab.PREVIEW))
		);
		this.withTooltip(tabs.get(0), () -> EditorTooltips.ofKeys("editor.family.tab.coverage.tooltip")).active = this.tab != Tab.COVERAGE;
		this.withTooltip(tabs.get(1), () -> EditorTooltips.ofKeys("editor.family.tab.preview.tooltip")).active = this.tab != Tab.PREVIEW;

		EditBox previousSearch = this.coverageSearchWidget;
		this.coverageSearchWidget = null;
		this.gridWidget = null;
		this.particleButton = null;
		this.templatesWidget = null;
		this.tickRateWidget = null;

		if (this.tab == Tab.COVERAGE) {
			int halfRight = (rightWidth - EditorStyle.BUTTON_GAP) / 2;
			this.coverageSearchWidget = this.addSearchWidget(rightX, contentTop, halfRight, previousSearch, (ignored) -> this.applyResults());
			Button filterButton = this.addRenderableWidget(Button.builder(FamilyTexts.filter(this.filter), (button) -> {
				this.filter = this.filter.next(InputUtils.hasShiftDown() ? -1 : 1);
				button.setMessage(FamilyTexts.filter(this.filter));
				this.applyResults();
			}).bounds(rightX + halfRight + EditorStyle.BUTTON_GAP, contentTop, rightWidth - halfRight - EditorStyle.BUTTON_GAP, EditorStyle.BUTTON_HEIGHT).build());
			this.withTooltip(filterButton, () -> EditorTooltips.ofKeys("editor.family.filter.tooltip"));

			this.gridWidget = this.addRenderableWidget(new CoverageGridWidget(rightX, bodyTop, rightWidth, contentBottom - bodyTop, ItemParticles.text("editor.family.coverage.preview"), (stack) -> {
				if (stack != null) {
					this.setPreviewItem(stack.getItem());
					this.setTab(Tab.PREVIEW);
				}
			}));
			this.applyResults();
		} else {
			List<Button> previewRow = this.addButtonRow(rightX, contentTop, rightWidth,
					Button.builder(this.getItemText(), (button) -> this.pickPreviewItem()),
					Button.builder(this.getParticleText(), (button) -> this.cycleParticle(InputUtils.hasShiftDown() ? -1 : 1))
			);
			this.withTooltip(previewRow.get(0), () -> EditorTooltips.ofKeys("editor.family.preview.item.tooltip"));
			this.particleButton = this.withTooltip(previewRow.get(1), () -> EditorTooltips.ofKeys("editor.family.preview.particle.tooltip"));

			int controlsRow = nextRow(contentTop);
			this.addPreviewControls(this.livePreview, rightX, controlsRow, rightWidth);

			this.previewX = rightX;
			this.previewY = panelTop(controlsRow);
			this.previewWidth = rightWidth;
			this.previewHeight = contentBottom - this.previewY;
			this.previewDirty = true;

			int segmentGap = EditorStyle.BUTTON_GAP;
			this.liveHeight = this.previewHeight / 2;
			this.bottomY = this.previewY + this.liveHeight + segmentGap;
			this.bottomHeight = this.previewHeight - this.liveHeight - segmentGap;
			this.areaWidth = (this.previewWidth - segmentGap) / 2;
			this.templatesX = this.previewX + this.areaWidth + segmentGap;
			this.templatesWidth = this.previewWidth - this.areaWidth - segmentGap;
			this.livePreview.setArea(this.previewX, this.previewY, this.previewWidth, this.liveHeight);
			this.livePreview.setTicksPerSecond(this.ticksPerSecond);
			this.registerPreview(this.livePreview);

			int border = EditorStyle.PANEL_BORDER;
			int segmentTop = this.getSegmentContentTop();
			EditorPackResources resources = this.edited.getSession().getResources();
			this.templatesWidget = this.addRenderableWidget(new TemplatesPreviewWidget(this.templatesX + border, segmentTop, this.templatesWidth - border * 2, this.bottomY + this.bottomHeight - border - segmentTop, (template) -> {
				Identifier texture = template.withPrefix(TextureGenerationManager.FAMILY_TEXTURES_PREFIX);
				return resources == null ? texture : resources.getWorkingTexture(texture);
			}));
			this.templatesGeneration = -1;
			this.templatesState = null;

			this.tickRateWidget = this.addRenderableWidget(new TickRateBox(this.font, rightX + rightWidth - TickRateBox.WIDTH, firstRow, this.ticksPerSecond, (ticksPerSecond) -> {
				this.ticksPerSecond = ticksPerSecond;
				this.livePreview.setTicksPerSecond(ticksPerSecond);
			}));
		}

		this.withTooltip(this.addRenderableWidget(Button.builder(ItemParticles.text("editor.family.explain"), (button) -> this.openExplain())
				.bounds(panelX, firstRow, panelWidth, EditorStyle.BUTTON_HEIGHT)
				.build()), () -> EditorTooltips.ofKeys("editor.family.explain.tooltip"));

		this.tooltipsButton = this.addRenderableWidget(Button.builder(EditorTooltips.getToggleText(), (button) -> {
			EditorTooltips.toggle();
			this.tooltipsButton.setMessage(EditorTooltips.getToggleText());
		}).bounds(panelX, secondRow, panelWidth, EditorStyle.BUTTON_HEIGHT).build());

		this.addButtonRow(rightX, secondRow, rightWidth,
				Button.builder(ItemParticles.text("editor.config.done"), (button) -> this.done()),
				Button.builder(CommonComponents.GUI_CANCEL, (button) -> this.onClose())
		);

		this.rebuildPanel();
		if (previousPanel != null) {
			this.panelWidget.setClip(previousPanel.getClipX(), previousPanel.getClipY());
		}

		this.addReturnToGameButton();
		this.addOpenFolderButton(this.edited.getSession(), this.edited::getTargetFile);
	}

	private int getSegmentContentTop() {
		int labelHeight = 12;
		return this.bottomY + EditorStyle.SCREEN_OFFSET + labelHeight;
	}

	@Override
	protected boolean hasHintsToggle() {
		return true;
	}

	private void rebuildPanel() {
		ConfigFieldsBuilder builder = new ConfigFieldsBuilder(this.panelWidget, this::onChanged, this::rebuildPanel, this.edited, null);
		this.panelWidget.setRows(builder.build(this.edited.getConfig()));
	}

	private void onChanged() {
		this.edited.markDirty();
		this.coverageDirty = true;
		this.previewDirty = true;
		this.lastChangeTime = Util.getMillis();
	}

	private ItemStack getPreviewStack() {
		return this.previewItem == null ? ItemStack.EMPTY : ItemStackUtils.create(this.previewItem);
	}

	private void setTab(Tab tab) {
		if (this.tab == tab) {
			return;
		}
		this.tab = tab;
		this.rebuildWidgets();
	}

	private void updateCoverage() {
		long debounce = 250L;
		if (!this.coverageDirty || Util.getMillis() - this.lastChangeTime < debounce) {
			return;
		}
		this.coverageDirty = false;
		this.coverage = FamilyCoverage.create(this.edited.getSession(), this.edited.getId(), this.edited.getConfig());
		Family family = this.coverage.find(this.edited.getId());
		this.results = family == null ? List.of() : this.coverage.evaluateAll(family);
		if (this.previewItem == null) {
			this.previewItem = this.findDefaultPreviewItem();
			this.previewDirty = true;
		}
		this.applyResults();
	}

	@Nullable
	private Item findDefaultPreviewItem() {
		for (Status status : List.of(Status.WINNER, Status.OVERRIDDEN)) {
			for (Result result : this.results) {
				if (result.status() == status) {
					return result.item();
				}
			}
		}
		return null;
	}

	private void applyResults() {
		if (this.gridWidget == null || this.coverageSearchWidget == null) {
			return;
		}
		double scroll = this.gridWidget.scrollAmount();
		this.gridWidget.setResults(this.results, this.filter, this.coverageSearchWidget.getValue());
		this.gridWidget.setScrollAmount(scroll);
	}

	private Component getItemText() {
		Component name = this.previewItem == null ? ItemParticles.text("editor.family.preview.no_item") : this.previewItem.getName(ItemStackUtils.create(this.previewItem));
		return ItemParticles.text("editor.family.preview.item", name);
	}

	private Component getParticleText() {
		List<FamilyParticle> particles = this.edited.getConfig().getParticles();
		if (particles.isEmpty()) {
			return ItemParticles.text("editor.family.preview.no_particles");
		}
		return ItemParticles.text("editor.family.preview.particle", this.getParticleIndex() + 1, particles.size());
	}

	private int getParticleIndex() {
		int size = this.edited.getConfig().getParticles().size();
		return size == 0 ? 0 : Math.floorMod(this.particleIndex, size);
	}

	@Nullable
	private FamilyParticle getParticle() {
		List<FamilyParticle> particles = this.edited.getConfig().getParticles();
		return particles.isEmpty() ? null : particles.get(this.getParticleIndex());
	}

	private void cycleParticle(int direction) {
		this.particleIndex = this.getParticleIndex() + direction;
		this.previewDirty = true;
		if (this.particleButton != null) {
			this.particleButton.setMessage(this.getParticleText());
		}
	}

	private void setPreviewItem(Item item) {
		this.previewItem = item;
		this.previewDirty = true;
		for (FamilyParticle particle : this.edited.getConfig().getParticles()) {
			EditorSamples.prefill(FamilyNbtHolders.get(particle.getBasicHolder()), item, List.of(ItemStackUtils.create(item)));
		}
	}

	private void pickPreviewItem() {
		EditorItemsIndex index = this.edited.getSession().getItemsIndex();
		ItemSelectionScreen screen = new ItemSelectionScreen(this, ItemParticles.text("editor.family.preview.pick_item"), index, false, false, (item) -> {
			this.setPreviewItem(item);
			ScreenUtils.set(this);
		});
		screen.setInitialItem(this.previewItem);
		ScreenUtils.set(screen);
	}

	private void openExplain() {
		FamilyCoverage coverage = FamilyCoverage.create(this.edited.getSession(), this.edited.getId(), this.edited.getConfig());
		ScreenUtils.set(new FamilyExplainScreen(this, coverage, this.edited.getSession().getItemsIndex(), this.previewItem, this.edited.getId()));
	}

	private void rename() {
		ScreenUtils.set(new NameInputScreen(
				this,
				ItemParticles.text("editor.family.rename.title"),
				ItemParticles.text("editor.config.name"),
				ItemParticles.text("editor.config.rename.confirm"),
				this.edited.getPath(),
				ParticlesPackLayout::isValidConfigPath,
				(path) -> {
					this.edited.setPath(path);
					this.coverageDirty = true;
					ScreenUtils.set(this);
				},
				(path) -> ItemParticles.text("editor.family.name.subfolder_hint")
		));
	}

	private void done() {
		if (!this.edited.isChangedExternally()) {
			this.save();
			return;
		}
		ScreenUtils.set(new MossyConfirmScreen(
				(confirmed) -> {
					if (confirmed) {
						this.save();
						return;
					}
					ScreenUtils.set(this);
				},
				ItemParticles.text("editor.external_change.title").withStyle(ChatFormatting.GOLD),
				ItemParticles.text("editor.external_change.message").append("\n").append(Component.literal(this.edited.getPackRelativePath()).withStyle(ChatFormatting.GRAY)),
				ItemParticles.text("editor.external_change.overwrite"),
				CommonComponents.GUI_CANCEL
		));
	}

	private void save() {
		try {
			this.edited.apply();
		} catch (IOException e) {
			ItemParticlesClient.LOGGER.error("Failed to save particle family \"{}\":", this.edited.getFullPath(), e);
		}
		this.preview.close();
		ScreenUtils.set(this.parent);
	}

	@Override
	protected void renderPanels(GuiGraphicsExtractor context) {
		if (this.gridWidget != null) {
			BackgroundRenderer.drawTransparencyBackground(context, this.gridWidget.getX(), this.gridWidget.getY(), this.gridWidget.getWidth(), this.gridWidget.getHeight(), true);
		}
		if (this.tab == Tab.PREVIEW) {
			BackgroundRenderer.drawTransparencyBackground(context, this.previewX, this.previewY, this.previewWidth, this.liveHeight, true);
			BackgroundRenderer.drawTransparencyBackground(context, this.previewX, this.bottomY, this.areaWidth, this.bottomHeight, true);
			BackgroundRenderer.drawTransparencyBackground(context, this.templatesX, this.bottomY, this.templatesWidth, this.bottomHeight, true);
		}
	}

	@Override
	protected void renderEditor(GuiGraphicsExtractor context, int mouseX, int mouseY, float deltaTicks) {
		this.updateCoverage();
		if (this.tab == Tab.PREVIEW) {
			this.updatePreviewRequest();
			this.updateTemplates();
		}
		this.renderScreen(context, mouseX, mouseY, deltaTicks);
		this.renderTitle(context);
		if (this.tickRateWidget != null) {
			this.tickRateWidget.renderLabel(context, this.font, this.previewX);
		}

		if (this.tab == Tab.PREVIEW) {
			this.renderPreview(context, mouseX, mouseY);
		}

		this.renderWidgetTooltips(context, mouseX, mouseY);
	}

	private void updatePreviewRequest() {
		if (!this.previewDirty) {
			return;
		}
		this.previewDirty = false;
		this.preview.request(this.previewItem, this.getParticle());
		if (this.particleButton != null) {
			this.particleButton.setMessage(this.getParticleText());
		}
	}

	private void renderPreview(GuiGraphicsExtractor context, int mouseX, int mouseY) {
		int padding = EditorStyle.SCREEN_OFFSET;
		State state = this.preview.getState();

		this.renderLive(context, state);

		context.text(this.font, ItemParticles.text("editor.family.preview.area"), this.previewX + padding, this.bottomY + padding, EditorStyle.TEXT_COLOR);
		context.text(this.font, ItemParticles.text("editor.family.preview.templates"), this.templatesX + padding, this.bottomY + padding, EditorStyle.TEXT_COLOR);
		if (state == State.READY) {
			int top = this.getSegmentContentTop();
			this.renderArea(context, this.previewX + padding, top, this.areaWidth - padding * 2, this.bottomY + this.bottomHeight - padding - top, mouseX, mouseY);
		} else {
			this.areaView.hide();
		}
	}

	private void updateTemplates() {
		if (this.templatesWidget == null) {
			return;
		}
		State state = this.preview.getState();
		WidgetUtils.setVisible(this.templatesWidget, state == State.READY);
		if (this.templatesGeneration == this.preview.getGeneration() && this.templatesState == state) {
			return;
		}
		this.templatesGeneration = this.preview.getGeneration();
		this.templatesState = state;
		if (this.preview.isRecolorDisabled()) {
			this.templatesWidget.setEntries(List.of(), ItemParticles.text("editor.family.preview.recolor_disabled"), this.preview::getItemColor);
			return;
		}
		this.templatesWidget.setEntries(this.preview.getTemplates(), ItemParticles.text("editor.family.preview.no_templates"), this.preview::getItemColor);
	}

	private void renderLive(GuiGraphicsExtractor context, State state) {
		int centerX = this.previewX + this.previewWidth / 2;
		if (state != State.READY) {
			if (!this.livePreview.getScene().hasSource(null)) {
				this.livePreview.getScene().setSource(null, List.of());
			}
			String key = switch (state) {
				case LOADING -> "editor.family.preview.loading";
				case FAILED -> "editor.family.preview.failed";
				default -> "editor.family.preview.empty";
			};
			EditorStyle.drawCenteredLines(context, this.font, ItemParticles.text(key), centerX, this.previewY + this.liveHeight / 2, this.previewWidth - EditorStyle.SCREEN_OFFSET * 2, EditorStyle.SECONDARY_TEXT_COLOR);
			return;
		}

		ParticleConfig config = this.preview.getParticleConfig();
		ParticleHolder holder = this.preview.getHolder();
		if (!this.livePreview.getScene().hasSource(config)) {
			this.livePreview.getScene().setSource(config, holder == null ? List.of() : List.of(holder));
		}
		this.livePreview.render(context, this.getPreviewStack());

		String problemKey = this.preview.getProblemKey();
		if (problemKey != null) {
			EditorStyle.drawCenteredLines(context, this.font, ItemParticles.text(problemKey).withStyle(ChatFormatting.GOLD), centerX, this.previewY + this.liveHeight - this.font.lineHeight * 2, this.previewWidth - EditorStyle.SCREEN_OFFSET * 2, EditorStyle.SECONDARY_TEXT_COLOR);
		}
	}

	private void renderArea(GuiGraphicsExtractor context, int x, int y, int width, int height, int mouseX, int mouseY) {
		int top = y;
		if (this.preview.isUsesAutoArea() && this.preview.isAutoAreaEmpty()) {
			top += EditorStyle.drawLines(context, this.font, ItemParticles.text("editor.family.preview.area.fallback"), x, top, width, EditorStyle.SECONDARY_TEXT_COLOR) + EditorStyle.BUTTON_GAP;
		}
		if (this.areaGeneration != this.preview.getGeneration()) {
			this.areaGeneration = this.preview.getGeneration();
			this.areaView.reset();
		}
		this.areaView.render(context, this.font, this.preview.getAreaTextures(), this.livePreview.getScene().getLastSpawnPoint(), x, top, width, y + height - top, mouseX, mouseY);
	}

	private boolean isAreaActive() {
		return this.tab == Tab.PREVIEW && this.preview.getState() == State.READY;
	}

	@Override
	protected boolean previewClicked(double mouseX, double mouseY, int button) {
		if (super.previewClicked(mouseX, mouseY, button)) {
			return true;
		}
		return this.isAreaActive() && this.areaView.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	protected boolean onScrolled(double mouseX, double mouseY, double amount) {
		return this.isAreaActive() && this.areaView.mouseScrolled(mouseX, mouseY, amount);
	}

	@Override
	protected boolean onDragged(double mouseX, double mouseY, double deltaX, double deltaY) {
		return this.areaView.mouseDragged(deltaX, deltaY);
	}

	@Override
	protected void onReleased(double mouseX, double mouseY) {
		this.areaView.mouseReleased();
	}

	@Override
	protected boolean onCopy(int mouseX, int mouseY) {
		return FieldClipboard.copyHovered(this.panelWidget, mouseX, mouseY);
	}

	@Override
	protected boolean onPaste(int mouseX, int mouseY) {
		return FieldClipboard.pasteHovered(this.panelWidget, mouseX, mouseY);
	}

	@Override
	public void onClose() {
		this.preview.close();
		ScreenUtils.set(this.parent);
	}

	private enum Tab {
		COVERAGE,
		PREVIEW
	}
}
