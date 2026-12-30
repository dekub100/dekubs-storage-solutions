package com.dekubs.dekubsstorage.client.screen.ui;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class UiScrollbar extends AbstractWidget {
	private final GridScrollModel model;
	private final Runnable onChanged;
	private boolean dragging;
	private int dragOffset;

	public UiScrollbar(int x, int y, int width, int height, GridScrollModel model, Runnable onChanged) {
		super(x, y, width, height, Component.empty());
		this.model = model;
		this.onChanged = onChanged;
	}

	private int thumbY() {
		return this.getY() + this.model.thumbOffset(this.getHeight());
	}

	private boolean overThumb(double mouseY) {
		int thumbY = this.thumbY();
		return mouseY >= thumbY && mouseY < thumbY + UiTheme.SCROLLBAR_THUMB_HEIGHT;
	}

	private void applyThumbTop(double thumbTop) {
		int offset = (int) Math.round(thumbTop - this.getY());
		if (this.model.setTopRow(this.model.topRowForThumbOffset(offset, this.getHeight()))) {
			this.onChanged.run();
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!this.visible || event.button() != 1 || !this.isMouseOver(event.x(), event.y())) {
			return false;
		}
		if (!this.model.scrollable()) {
			return true;
		}
		if (this.overThumb(event.y())) {
			this.dragOffset = (int) Math.round(event.y()) - this.thumbY();
		} else {
			int targetRow = this.model.topRowForTrackClick((int) Math.round(event.y()), this.getY(), this.getHeight());
			if (this.model.setTopRow(targetRow)) {
				this.onChanged.run();
			}
			this.dragOffset = (int) Math.round(event.y()) - this.thumbY();
		}
		this.dragging = true;
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!this.dragging || event.button() != 1) {
			return false;
		}
		this.applyThumbTop(event.y() - this.dragOffset);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (event.button() != 1) {
			return false;
		}
		this.dragging = false;
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (!this.visible || !this.isMouseOver(x, y) || !this.model.scrollable()) {
			return false;
		}
		int delta = scrollY > 0.0 ? -1 : (scrollY < 0.0 ? 1 : 0);
		if (delta != 0 && this.model.scrollByRows(delta)) {
			this.onChanged.run();
		}
		return true;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.fill(this.getX(), this.getY(), this.getRight(), this.getBottom(), UiTheme.TRACK);
		if (this.model.scrollable()) {
			graphics.blitSprite(
				net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
				UiTheme.SCROLLBAR_THUMB,
				this.getX(),
				this.thumbY(),
				UiTheme.SCROLLBAR_WIDTH,
				UiTheme.SCROLLBAR_THUMB_HEIGHT
			);
		}
		if (this.dragging) {
			graphics.requestCursor(CursorTypes.RESIZE_NS);
		} else if (this.isMouseOver(mouseX, mouseY)) {
			graphics.requestCursor(this.model.scrollable() ? CursorTypes.POINTING_HAND : CursorTypes.NOT_ALLOWED);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}
}
