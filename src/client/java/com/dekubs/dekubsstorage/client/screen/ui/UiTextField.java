package com.dekubs.dekubsstorage.client.screen.ui;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

public class UiTextField extends EditBox {
	private static final int NO_ICON_INSET = 8;
	private static final int ICON_INSET = 24;
	private final int fieldX;
	private final int fieldY;
	private final int fieldWidth;
	private final int fieldHeight;
	private final @Nullable Identifier leadingIcon;
	private boolean editableState = true;

	public UiTextField(
		Font font,
		int x,
		int y,
		int width,
		int height,
		@Nullable Identifier leadingIcon,
		Component narration
	) {
		super(
			font,
			x + (leadingIcon == null ? NO_ICON_INSET : ICON_INSET),
			y + Math.max(1, (height - 8) / 2),
			Math.max(1, width - (leadingIcon == null ? NO_ICON_INSET : ICON_INSET) - 6),
			8,
			narration
		);
		this.fieldX = x;
		this.fieldY = y;
		this.fieldWidth = width;
		this.fieldHeight = height;
		this.leadingIcon = leadingIcon;
		this.setBordered(false);
		this.setTextColor(UiTheme.INPUT_TEXT);
		this.setTextColorUneditable(UiTheme.TEXT_MUTED);
		this.setTextShadow(false);
	}

	@Override
	public void setEditable(boolean editable) {
		this.editableState = editable;
		super.setEditable(editable);
	}

	public boolean isEditableState() {
		return this.editableState;
	}

	@Override
	public boolean isMouseOver(double mouseX, double mouseY) {
		return this.active
			&& mouseX >= this.fieldX
			&& mouseY >= this.fieldY
			&& mouseX < this.fieldX + this.fieldWidth
			&& mouseY < this.fieldY + this.fieldHeight;
	}

	@Override
	public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		if (!this.visible) {
			return;
		}
		UiDraw.buttonSprite(
			graphics,
			this.isFocused() ? UiTheme.TEXT_FIELD_FOCUSED : UiTheme.TEXT_FIELD,
			this.fieldX,
			this.fieldY,
			this.fieldWidth,
			this.fieldHeight
		);
		if (this.leadingIcon != null) {
			UiDraw.icon(
				graphics,
				this.leadingIcon,
				this.fieldX + 4,
				this.fieldY + (this.fieldHeight - UiTheme.ICON_SIZE) / 2,
				UiTheme.ICON_DISABLED
			);
		}
		super.extractWidgetRenderState(graphics, mouseX, mouseY, a);
		if (this.isMouseOver(mouseX, mouseY) && !this.isFocused()) {
			graphics.requestCursor(this.editableState ? CursorTypes.IBEAM : CursorTypes.NOT_ALLOWED);
		}
	}
}
