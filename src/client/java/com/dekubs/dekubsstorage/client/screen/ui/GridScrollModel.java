package com.dekubs.dekubsstorage.client.screen.ui;

import com.dekubs.dekubsstorage.network.StorageHubLimits;
import net.minecraft.util.Mth;

public final class GridScrollModel {
	private int totalEntries;
	private int topRow;

	public int totalEntries() {
		return this.totalEntries;
	}

	public int topRow() {
		return this.topRow;
	}

	public void setTotalEntries(int totalEntries, boolean clampTopRow) {
		this.totalEntries = Math.max(0, totalEntries);
		if (clampTopRow) {
			this.topRow = Mth.clamp(this.topRow, 0, this.maxTopRow());
		}
	}

	public int maxTopRow() {
		int rows = (this.totalEntries + StorageHubLimits.GRID_COLUMNS - 1) / StorageHubLimits.GRID_COLUMNS;
		return Math.max(0, rows - StorageHubLimits.GRID_ROWS);
	}

	public boolean scrollable() {
		return this.maxTopRow() > 0;
	}

	public boolean scrollByRows(int deltaRows) {
		return this.setTopRow(this.topRow + deltaRows);
	}

	public boolean setTopRow(int row) {
		int clamped = Mth.clamp(row, 0, this.maxTopRow());
		if (clamped == this.topRow) {
			return false;
		}
		this.topRow = clamped;
		return true;
	}

	public int thumbOffset(int trackHeight) {
		int maxOffset = Math.max(0, trackHeight - UiTheme.SCROLLBAR_THUMB_HEIGHT);
		int maxRow = this.maxTopRow();
		if (maxRow <= 0 || maxOffset <= 0) {
			return 0;
		}
		return (int) Math.round((double) this.topRow / (double) maxRow * maxOffset);
	}

	public int topRowForThumbOffset(int offset, int trackHeight) {
		int maxOffset = Math.max(0, trackHeight - UiTheme.SCROLLBAR_THUMB_HEIGHT);
		int maxRow = this.maxTopRow();
		if (maxRow <= 0 || maxOffset <= 0) {
			return 0;
		}
		double ratio = Mth.clamp((double) offset / (double) maxOffset, 0.0, 1.0);
		return (int) Math.round(ratio * maxRow);
	}

	public int topRowForTrackClick(int mouseY, int trackY, int trackHeight) {
		int thumbOffset = mouseY - trackY - UiTheme.SCROLLBAR_THUMB_HEIGHT / 2;
		return this.topRowForThumbOffset(thumbOffset, trackHeight);
	}
}
