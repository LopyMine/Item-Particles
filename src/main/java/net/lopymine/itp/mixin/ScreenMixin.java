package net.lopymine.itp.mixin;

import net.lopymine.itp.editor.widget.EditorScreen;
import net.lopymine.itp.family.gui.ParticlesLinkingInfo;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public class ScreenMixin {

	@Shadow public int width;

	@Shadow public int height;

	@Inject(
			at = @At(
					value = "INVOKE",
					//? if >=26.4 {
					/*target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
					*///?} elif >=26.1 {
					target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
					//?} else {
					/*target = "Lnet/minecraft/client/gui/screens/Screen;render(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
					*///?}
					shift = Shift.AFTER
			),
			//? if >=26.1 {
			method = "extractRenderStateWithTooltipAndSubtitles"
			//?} elif >=1.21.9 {
			/*method = "renderWithTooltipAndSubtitles"
			*///?} else {
			/*method = "renderWithTooltip"
			*///?}
	)
	//? if >=26.4 {
	/*private void renderLinkingInfo(GuiGraphicsExtractor context, CallbackInfo ci) {
		int mouseX = context.mouseX();
		int mouseY = context.mouseY();
	*///?} else {
	private void renderLinkingInfo(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
	//?}
		int linkingX = this.width - 5 - 8;
		int linkingY = 5;
		if ((Object) this instanceof EditorScreen editorScreen && editorScreen.getTopButton() != null) {
			int linkingOffset = 4;
			linkingX = editorScreen.getTopButton().getX() - 8 - linkingOffset;
			linkingY = editorScreen.getTopButton().getY();
		}
		ParticlesLinkingInfo.render(context, linkingX, linkingY, mouseX, mouseY);
	}
}