package net.lopymine.itp.editor.field;

import net.lopymine.itp.ItemParticles;
import net.lopymine.itp.editor.EditorStyle;
import org.jetbrains.annotations.Nullable;
public class EmptyRowWidget extends FieldRowWidget {

	public EmptyRowWidget(int indent, @Nullable GroupRowWidget group) {
		super(indent, group, ItemParticles.text("editor.field.empty"));
	}

	@Override
	protected int getTextColor() {
		return EditorStyle.SECONDARY_TEXT_COLOR;
	}

	@Override
	protected void layoutWidgets(int x, int y, int width) {

	}
}
