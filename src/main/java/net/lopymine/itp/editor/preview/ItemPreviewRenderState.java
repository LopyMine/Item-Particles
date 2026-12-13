package net.lopymine.itp.editor.preview;

//? if >=1.21.11 {

import net.minecraft.client.gui.navigation.ScreenRectangle;
//? if >=26.1 {
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
//?} else {
/*import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;
*///?}
import org.jetbrains.annotations.Nullable;
import org.joml.*;

public record ItemPreviewRenderState(
		PreviewScene scene,
		Matrix4fc view,
		int x0,
		int y0,
		int x1,
		int y1,
		float scale,
		boolean spawnPoints,
		@Nullable ScreenRectangle scissorArea,
		@Nullable ScreenRectangle bounds
) implements PictureInPictureRenderState {

	public ItemPreviewRenderState(PreviewScene scene, Matrix4fc view, int x0, int y0, int x1, int y1, float scale, boolean spawnPoints, @Nullable ScreenRectangle scissorArea) {
		this(scene, view, x0, y0, x1, y1, scale, spawnPoints, scissorArea, PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea));
	}
}
//?}
