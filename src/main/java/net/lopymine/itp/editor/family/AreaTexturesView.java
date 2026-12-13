package net.lopymine.itp.editor.family;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.lopymine.itp.editor.EditorStyle;
import net.lopymine.itp.editor.family.FamilyPreview.AreaTexture;
import net.lopymine.itp.editor.preview.ItemPreview;
import net.lopymine.itp.manager.ItemParticleManager.SpawnPoint;
import net.lopymine.itp.utils.TickUtils;
import net.lopymine.itp.yacl.screen.CursorTooltipPositioner;
import net.minecraft.client.gui.*;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public class AreaTexturesView {

	private static final double MIN_ZOOM = 1.0D;
	private static final double MAX_ZOOM = 8.0D;

	private int viewX;
	private int viewY;
	private int viewWidth;
	private int viewHeight;

	private double zoom = MIN_ZOOM;
	private double targetZoom = MIN_ZOOM;
	private double focusX;
	private double focusY;
	private double anchorX;
	private double anchorY;
	private boolean panning;
	private boolean focusInitialized;

	public void reset() {
		this.zoom = MIN_ZOOM;
		this.targetZoom = MIN_ZOOM;
		this.panning = false;
		this.focusInitialized = false;
	}

	public void hide() {
		this.viewWidth = 0;
		this.viewHeight = 0;
		this.panning = false;
	}

	private void setViewport(int x, int y, int width, int height) {
		boolean changed = this.viewX != x || this.viewY != y || this.viewWidth != width || this.viewHeight != height;
		this.viewX = x;
		this.viewY = y;
		this.viewWidth = width;
		this.viewHeight = height;
		if (!this.focusInitialized || changed && this.zoom <= MIN_ZOOM) {
			this.focusX = x + width / 2.0D;
			this.focusY = y + height / 2.0D;
			this.focusInitialized = true;
		}
		this.clampFocus();
	}

	public boolean isHovered(double mouseX, double mouseY) {
		return mouseX >= this.viewX && mouseX < this.viewX + this.viewWidth && mouseY >= this.viewY && mouseY < this.viewY + this.viewHeight;
	}

	private boolean isZoomed() {
		return this.zoom > MIN_ZOOM + 0.001D || this.targetZoom > MIN_ZOOM;
	}

	private double getCenterX() {
		return this.viewX + this.viewWidth / 2.0D;
	}

	private double getCenterY() {
		return this.viewY + this.viewHeight / 2.0D;
	}

	private double toScreenX(double x) {
		return this.getCenterX() + (x - this.focusX) * this.zoom;
	}

	private double toScreenY(double y) {
		return this.getCenterY() + (y - this.focusY) * this.zoom;
	}

	private double toBaseX(double screenX) {
		return this.focusX + (screenX - this.getCenterX()) / this.zoom;
	}

	private double toBaseY(double screenY) {
		return this.focusY + (screenY - this.getCenterY()) / this.zoom;
	}

	private void clampFocus() {
		double halfWidth = this.viewWidth / 2.0D / this.zoom;
		double halfHeight = this.viewHeight / 2.0D / this.zoom;
		this.focusX = Math.max(this.viewX + halfWidth, Math.min(this.viewX + this.viewWidth - halfWidth, this.focusX));
		this.focusY = Math.max(this.viewY + halfHeight, Math.min(this.viewY + this.viewHeight - halfHeight, this.focusY));
	}

	private void tickZoom() {
		if (this.zoom == this.targetZoom) {
			return;
		}
		double seconds = Math.min(TickUtils.getRealtimeDeltaTicks() / 20.0D, 0.1D);
		double sharpness = 14.0D;
		double baseX = this.toBaseX(this.anchorX);
		double baseY = this.toBaseY(this.anchorY);

		this.zoom += (this.targetZoom - this.zoom) * (1.0D - Math.exp(-sharpness * seconds));
		if (Math.abs(this.zoom - this.targetZoom) < 0.002D) {
			this.zoom = this.targetZoom;
		}

		this.focusX = baseX - (this.anchorX - this.getCenterX()) / this.zoom;
		this.focusY = baseY - (this.anchorY - this.getCenterY()) / this.zoom;
		this.clampFocus();
	}

	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (amount == 0.0D || !this.isHovered(mouseX, mouseY)) {
			return false;
		}
		double zoomStep = 1.25D;
		this.targetZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, this.targetZoom * Math.pow(zoomStep, amount)));
		this.anchorX = mouseX;
		this.anchorY = mouseY;
		return true;
	}

	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button != InputConstants.MOUSE_BUTTON_LEFT || !this.isZoomed() || !this.isHovered(mouseX, mouseY)) {
			return false;
		}
		this.panning = true;
		return true;
	}

	public boolean mouseDragged(double deltaX, double deltaY) {
		if (!this.panning) {
			return false;
		}
		this.focusX -= deltaX / this.zoom;
		this.focusY -= deltaY / this.zoom;
		this.clampFocus();
		return true;
	}

	public void mouseReleased() {
		this.panning = false;
	}

	public void render(GuiGraphicsExtractor context, Font font, List<AreaTexture> textures, @Nullable SpawnPoint lastPoint, int x, int y, int width, int height, int mouseX, int mouseY) {
		if (textures.isEmpty() || width <= 0 || height <= 0) {
			this.hide();
			return;
		}
		this.setViewport(x, y, width, height);
		this.tickZoom();

		int gap = EditorStyle.BUTTON_GAP;
		int columns = 1;
		int tileSize = 0;
		for (int candidate = 1; candidate <= textures.size(); candidate++) {
			int rows = (textures.size() + candidate - 1) / candidate;
			int size = Math.min((width - gap * (candidate - 1)) / candidate, (height - gap * (rows - 1)) / rows);
			if (size > tileSize) {
				tileSize = size;
				columns = candidate;
			}
		}
		if (tileSize <= 0) {
			return;
		}

		int rows = (textures.size() + columns - 1) / columns;
		int gridWidth = columns * tileSize + (columns - 1) * gap;
		int gridHeight = rows * tileSize + (rows - 1) * gap;
		int left = x + (width - gridWidth) / 2;
		int upper = y + (height - gridHeight) / 2;

		boolean mouseInside = this.isHovered(mouseX, mouseY);
		double baseMouseX = this.toBaseX(mouseX);
		double baseMouseY = this.toBaseY(mouseY);

		context.enableScissor(x, y, x + width, y + height);
		AreaTexture hovered = null;
		for (int i = 0; i < textures.size(); i++) {
			AreaTexture texture = textures.get(i);
			int tileX = left + (i % columns) * (tileSize + gap);
			int tileY = upper + (i / columns) * (tileSize + gap);
			this.renderTexture(context, texture, lastPoint, tileX, tileY, tileSize);
			if (mouseInside && baseMouseX >= tileX && baseMouseX < tileX + tileSize && baseMouseY >= tileY && baseMouseY < tileY + tileSize) {
				hovered = texture;
			}
		}
		context.disableScissor();

		this.renderZoomLabel(context, font);

		if (hovered != null) {
			CursorTooltipPositioner.render(context, List.of(Component.literal(hovered.texture().toString())), mouseX, mouseY);
		}
	}

	private void renderTexture(GuiGraphicsExtractor context, AreaTexture texture, @Nullable SpawnPoint lastPoint, int tileX, int tileY, int tileSize) {
		int textureSize = Math.max(texture.width(), texture.height());
		int size = tileSize >= textureSize ? tileSize / textureSize * textureSize : tileSize;
		int drawWidth = size * texture.width() / textureSize;
		int drawHeight = size * texture.height() / textureSize;
		double left = tileX + (tileSize - drawWidth) / 2;
		double upper = tileY + (tileSize - drawHeight) / 2;
		double pixelWidth = (double) drawWidth / texture.width();
		double pixelHeight = (double) drawHeight / texture.height();

		int textureLeft = (int) Math.round(this.toScreenX(left));
		int textureUpper = (int) Math.round(this.toScreenY(upper));
		int textureRight = (int) Math.round(this.toScreenX(left + drawWidth));
		int textureLower = (int) Math.round(this.toScreenY(upper + drawHeight));
		EditorStyle.drawTexture(context, texture.image(), textureLeft, textureUpper, textureRight - textureLeft, textureLower - textureUpper, -1);

		double screenPixelWidth = pixelWidth * this.zoom;
		double screenPixelHeight = pixelHeight * this.zoom;
		int markerWidth = Math.max(1, (int) Math.round(screenPixelWidth / 4.0D));
		int markerHeight = Math.max(1, (int) Math.round(screenPixelHeight / 4.0D));

		boolean[] mask = texture.mask();
		for (int i = 0; i < mask.length; i++) {
			if (!mask[i]) {
				continue;
			}
			int pixelX = i % texture.width();
			int pixelY = i / texture.width();
			double centerX = this.toScreenX(left + (pixelX + 0.5D) * pixelWidth);
			double centerY = this.toScreenY(upper + (pixelY + 0.5D) * pixelHeight);
			int markerLeft = (int) Math.round(centerX - markerWidth / 2.0D);
			int markerUpper = (int) Math.round(centerY - markerHeight / 2.0D);
			EditorStyle.fillInverted(context, markerLeft, markerUpper, markerLeft + markerWidth, markerUpper + markerHeight);
		}

		if (!ItemPreview.isSpawnPointsShown() || lastPoint == null || !lastPoint.texture().equals(texture.texture())) {
			return;
		}
		int pixelX = lastPoint.pixel().x();
		int pixelY = lastPoint.pixel().y();
		if (pixelX < 0 || pixelY < 0 || pixelX >= texture.width() || pixelY >= texture.height()) {
			return;
		}
		int outline = 1;
		int pointLeft = (int) Math.round(this.toScreenX(left + pixelX * pixelWidth));
		int pointRight = Math.max(pointLeft + 1, (int) Math.round(this.toScreenX(left + (pixelX + 1) * pixelWidth)));
		int pointUpper = (int) Math.round(this.toScreenY(upper + pixelY * pixelHeight));
		int pointLower = Math.max(pointUpper + 1, (int) Math.round(this.toScreenY(upper + (pixelY + 1) * pixelHeight)));
		context.fill(pointLeft - outline, pointUpper - outline, pointRight + outline, pointLower + outline, EditorStyle.SPAWN_POINT_OUTLINE_COLOR);
		context.fill(pointLeft, pointUpper, pointRight, pointLower, EditorStyle.HIGHLIGHT_COLOR);
	}

	private void renderZoomLabel(GuiGraphicsExtractor context, Font font) {
		if (this.zoom <= MIN_ZOOM + 0.01D) {
			return;
		}
		int alpha = (int) (Math.min(1.0D, (this.zoom - MIN_ZOOM) * 4.0D) * 255.0D);
		int padding = 2;
		String text = "x%.1f".formatted(this.zoom);
		context.text(font, text, this.viewX + this.viewWidth - padding - font.width(text), this.viewY + this.viewHeight - padding - font.lineHeight, (alpha << 24) | (EditorStyle.SECONDARY_TEXT_COLOR & 0xFFFFFF));
	}
}
