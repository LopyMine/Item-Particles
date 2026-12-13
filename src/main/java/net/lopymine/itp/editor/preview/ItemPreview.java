package net.lopymine.itp.editor.preview;

import com.mojang.blaze3d.platform.InputConstants;
import lombok.Getter;
import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.editor.EditorStyle;
import net.lopymine.itp.utils.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

//? if >=1.21.11 {
import net.lopymine.itp.mixin.GuiRenderStateAccessor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
//?}

@Getter
public class ItemPreview {

	@Getter
	private static boolean spawnPointsShown;

	private final PreviewScene scene = new PreviewScene();

	private int areaX;
	private int areaY;
	private int areaWidth;
	private int areaHeight;

	private float yaw;
	private float pitch;
	private float zoom = 1.0F;
	private float targetZoom = 1.0F;
	private boolean dragging;
	private boolean customized;

	public ItemPreview() {
		this.resetCamera();
	}

	public void setArea(int x, int y, int width, int height) {
		this.areaX = x;
		this.areaY = y;
		this.areaWidth = width;
		this.areaHeight = height;
	}

	public void setMode(PreviewDisplayMode mode) {
		this.scene.setMode(mode);
		if (!this.customized) {
			this.resetCamera();
		}
	}

	public void cycleMode() {
		this.setMode(this.scene.getMode().next());
	}

	public void resetCamera() {
		this.yaw = this.scene.getMode().getDefaultYaw();
		this.pitch = this.scene.getMode().getDefaultPitch();
		this.zoom = 1.0F;
		this.targetZoom = 1.0F;
		this.customized = false;
	}

	public static void toggleSpawnPoints() {
		spawnPointsShown = !spawnPointsShown;
	}

	public void setTicksPerSecond(double ticksPerSecond) {
		this.scene.setTicksPerSecond(ticksPerSecond);
	}

	public boolean isHovered(double mouseX, double mouseY) {
		return mouseX >= this.areaX && mouseX < this.areaX + this.areaWidth && mouseY >= this.areaY && mouseY < this.areaY + this.areaHeight;
	}

	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (!this.isHovered(mouseX, mouseY)) {
			return false;
		}
		if (button == InputConstants.MOUSE_BUTTON_LEFT) {
			this.dragging = true;
			return true;
		}
		if (button == InputConstants.MOUSE_BUTTON_RIGHT || button == InputConstants.MOUSE_BUTTON_MIDDLE) {
			this.scene.spawn(button == InputConstants.MOUSE_BUTTON_MIDDLE);
			return true;
		}
		return false;
	}

	public boolean mouseDragged(int button, double deltaX, double deltaY) {
		if (!this.dragging || button != InputConstants.MOUSE_BUTTON_LEFT) {
			return false;
		}
		float sensitivity = 0.8F;
		float maxPitch = 89.0F;
		this.yaw = Mth.wrapDegrees(this.yaw + (float) deltaX * sensitivity);
		this.pitch = MathUtils.clamp(this.pitch + (float) deltaY * sensitivity, -maxPitch, maxPitch);
		this.customized = true;
		return true;
	}

	public boolean mouseReleased(int button) {
		if (button == InputConstants.MOUSE_BUTTON_LEFT && this.dragging) {
			this.dragging = false;
			return true;
		}
		return false;
	}

	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		if (!this.isHovered(mouseX, mouseY)) {
			return false;
		}
		float zoomStep = 1.15F;
		float minZoom = 0.2F;
		float maxZoom = 8.0F;
		this.targetZoom = MathUtils.clamp(this.targetZoom * (float) Math.pow(zoomStep, amount), minZoom, maxZoom);
		this.customized = true;
		return true;
	}

	public void render(GuiGraphicsExtractor context, ItemStack stack) {
		this.tickZoom();
		this.scene.setFacing(this.getRotation().conjugate(new Quaternionf()));
		this.scene.advance(stack);

		int border = EditorStyle.PANEL_BORDER;
		int x0 = this.areaX + border;
		int y0 = this.areaY + border;
		int x1 = this.areaX + this.areaWidth - border;
		int y1 = this.areaY + this.areaHeight - border;
		if (x1 <= x0 || y1 <= y0) {
			return;
		}

		if (Minecraft.getInstance().level == null) {
			EditorStyle.drawCenteredLines(context, Minecraft.getInstance().font, ItemParticles.text("editor.preview.only_in_world"), (x0 + x1) / 2, (y0 + y1) / 2, x1 - x0 - EditorStyle.SCREEN_OFFSET * 2, EditorStyle.SECONDARY_TEXT_COLOR);
			return;
		}
		if (!this.scene.hasItem()) {
			return;
		}

		float fillRatio = 0.55F;
		float minSize = 0.25F;
		float baseScale = Math.min(x1 - x0, y1 - y0) * fillRatio / Math.max(this.scene.getSize(), minSize);
		Matrix4f view = new Matrix4f()
				.scale(this.zoom)
				.rotate(this.getRotation())
				.translate(-this.scene.getCenter().x(), -this.scene.getCenter().y(), -this.scene.getCenter().z());

		//? if >=1.21.11 {
		ScreenRectangle scissor = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0);
		ItemPreviewRenderState state = new ItemPreviewRenderState(this.scene, view, x0, y0, x1, y1, baseScale, spawnPointsShown, scissor);
		//? if >=26.1 {
		((GuiRenderStateAccessor) context).itemParticles$getGuiRenderState().addPicturesInPictureState(state);
		//?} else {
		/*((GuiRenderStateAccessor) context).itemParticles$getGuiRenderState().submitPicturesInPictureState(state);
		*///?}
		//?} else {
		/*LegacyItemPreviewRenderer.render(context, this.scene, view, x0, y0, x1, y1, baseScale, spawnPointsShown);
		*///?}
		this.renderZoomLabel(context, x1, y1);
	}

	private void tickZoom() {
		if (this.zoom == this.targetZoom) {
			return;
		}
		float seconds = Math.min((float) TickUtils.getRealtimeDeltaTicks() / 20.0F, 0.1F);
		float sharpness = 14.0F;
		this.zoom += (this.targetZoom - this.zoom) * (1.0F - (float) Math.exp(-sharpness * seconds));
		if (Math.abs(this.zoom - this.targetZoom) < 0.002F) {
			this.zoom = this.targetZoom;
		}
	}

	private void renderZoomLabel(GuiGraphicsExtractor context, int x1, int y1) {
		if (Math.abs(this.zoom - 1.0F) <= 0.01F) {
			return;
		}
		Font font = Minecraft.getInstance().font;
		int alpha = (int) (Math.min(1.0F, Math.abs(this.zoom - 1.0F) * 4.0F) * 255.0F);
		int padding = 5;
		String text = "x%.1f".formatted(this.zoom);
		context.text(font, text, x1 - padding - font.width(text), y1 - padding - font.lineHeight, (alpha << 24) | (EditorStyle.SECONDARY_TEXT_COLOR & 0xFFFFFF));
	}

	private Quaternionf getRotation() {
		return new Quaternionf()
				.rotationX((float) Math.toRadians(this.pitch))
				.rotateY((float) Math.toRadians(this.yaw));
	}
}
