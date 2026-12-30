package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.client.screen.ui.UiCardButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiIconButton;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

public abstract class ScaledPanelScreen extends Screen {
	private static final int SCREEN_MARGIN = 4;
	private final int panelWidth;
	private final int panelHeight;
	protected float renderScale = 1.0F;
	protected float virtualWidth;
	protected float virtualHeight;
	private int physicalMouseX;
	private int physicalMouseY;

	protected ScaledPanelScreen(Component title, int panelWidth, int panelHeight) {
		super(title);
		this.panelWidth = panelWidth;
		this.panelHeight = panelHeight;
	}

	protected void updateTransform() {
		float availableWidth = Math.max(1.0F, this.width - 2.0F * SCREEN_MARGIN);
		float availableHeight = Math.max(1.0F, this.height - 2.0F * SCREEN_MARGIN);
		this.renderScale = Math.min(1.0F, Math.min(availableWidth / this.panelWidth, availableHeight / this.panelHeight));
		if (this.renderScale <= 0.0F) {
			this.renderScale = 0.1F;
		}
		this.virtualWidth = this.width / this.renderScale;
		this.virtualHeight = this.height / this.renderScale;
	}

	protected double toLogicalX(double screenX) {
		return screenX / this.renderScale;
	}

	protected double toLogicalY(double screenY) {
		return screenY / this.renderScale;
	}

	private MouseButtonEvent toLogicalEvent(MouseButtonEvent event) {
		return new MouseButtonEvent(this.toLogicalX(event.x()), this.toLogicalY(event.y()), event.buttonInfo());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		this.updateTransform();
		this.extractTransparentBackground(graphics);
		int logicalMouseX = (int) Math.round(this.toLogicalX(mouseX));
		int logicalMouseY = (int) Math.round(this.toLogicalY(mouseY));
		graphics.pose().pushMatrix();
		graphics.pose().scale(this.renderScale, this.renderScale);
		this.extractPanelBackground(graphics, logicalMouseX, logicalMouseY);
		graphics.pose().popMatrix();
	}

	protected abstract void extractPanelBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY);

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		this.updateTransform();
		this.physicalMouseX = mouseX;
		this.physicalMouseY = mouseY;
		int logicalMouseX = (int) Math.round(this.toLogicalX(mouseX));
		int logicalMouseY = (int) Math.round(this.toLogicalY(mouseY));
		graphics.pose().pushMatrix();
		graphics.pose().scale(this.renderScale, this.renderScale);
		for (GuiEventListener child : this.children()) {
			if (child instanceof UiIconButton iconButton) {
				iconButton.setManualTooltip(true);
			} else if (child instanceof UiCardButton cardButton) {
				cardButton.setManualTooltip(true);
			}
			if (child instanceof Renderable renderable) {
				renderable.extractRenderState(graphics, logicalMouseX, logicalMouseY, a);
			}
			Component tooltip = null;
			if (child instanceof UiIconButton iconButton && iconButton.isHovered()) {
				tooltip = iconButton.tooltipText();
			} else if (child instanceof UiCardButton cardButton && cardButton.isHovered()) {
				tooltip = cardButton.tooltipText();
			}
			if (tooltip != null) {
				graphics.setTooltipForNextFrame(this.font, tooltip, this.physicalMouseX, this.physicalMouseY);
			}
		}
		this.extractPanelContents(graphics, logicalMouseX, logicalMouseY, a);
		graphics.pose().popMatrix();
	}

	protected abstract void extractPanelContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a);

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return super.mouseClicked(this.toLogicalEvent(event), doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return super.mouseReleased(this.toLogicalEvent(event));
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return super.mouseDragged(this.toLogicalEvent(event), dx / this.renderScale, dy / this.renderScale);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return super.mouseScrolled(this.toLogicalX(x), this.toLogicalY(y), scrollX, scrollY);
	}

	@Override
	public void mouseMoved(double x, double y) {
		super.mouseMoved(this.toLogicalX(x), this.toLogicalY(y));
	}
}
