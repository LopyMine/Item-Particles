package net.lopymine.itp.mixin;

//? if >=1.21.11 {

import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if >=26.1 {
import net.minecraft.client.renderer.state.gui.GuiRenderState;
//?} else {
/*import net.minecraft.client.gui.render.state.GuiRenderState;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiGraphicsExtractor.class)
public interface GuiRenderStateAccessor {

	@Accessor("guiRenderState")
	GuiRenderState itemParticles$getGuiRenderState();

}
//?}
