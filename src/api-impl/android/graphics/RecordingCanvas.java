package android.graphics;

import android.view.DisplayListCanvas;

/**
 * API 29+ recording canvas type. In ATL the real display-list canvas is
 * the GSK-backed GskCanvas (a subclass of this), so this class only
 * carries the API 29 surface apps and Compose cast to.
 */
public class RecordingCanvas extends DisplayListCanvas {

	/** Draw a graphics.RenderNode display list onto this canvas. */
	public void drawRenderNode(RenderNode node) {}
}
