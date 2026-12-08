package android.graphics;

import android.view.DisplayListCanvas;

/**
 * A recorded drawing. Backed by the same GSK display-list engine as
 * RenderNode, so it stays vector and can be replayed at any size, which
 * is how Android's Picture behaves.
 */
public class Picture {
	private final android.view.RenderNode node = android.view.RenderNode.create("Picture", null);
	private DisplayListCanvas canvas;
	private int width;
	private int height;

	public Canvas beginRecording(int width, int height) {
		this.width = width;
		this.height = height;
		this.canvas = node.start(width, height);
		return canvas;
	}

	public void endRecording() {
		if (canvas != null) {
			node.end(canvas);
			canvas = null;
		}
	}

	public boolean isRecording() {
		return canvas != null;
	}

	public int getWidth() {
		return width;
	}

	public int getHeight() {
		return height;
	}

	/* Replay into any canvas. */
	public void draw(Canvas canvas) {
		canvas.drawRenderNode(node);
	}
}
