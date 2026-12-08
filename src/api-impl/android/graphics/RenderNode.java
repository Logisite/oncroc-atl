package android.graphics;

import android.view.DisplayListCanvas;

/**
 * API 29+ public RenderNode.
 *
 * ATL's rendering engine lives in android.view.RenderNode (the pre-29
 * hidden class) and is already backed by GSK render nodes with patch
 * updates. This class is a typed front over that same engine, exposing it
 * under the name modern apps and Compose actually use, so there is one
 * renderer, not two.
 *
 * Gaps that are deliberately not faked here (recorded in parity ticket
 * 314): setRenderEffect (android.graphics.RenderEffect is absent), and
 * ambient/spot shadow colors are stored but the shadow nodes currently
 * render black.
 */
public class RenderNode {
	private static int next_id = 1;

	private final android.view.RenderNode impl;
	private final int id = next_id++;
	private RecordingCanvas recording_canvas;
	private boolean has_display_list;

	private int left, top, right, bottom;
	private boolean clip_to_bounds = true;
	private boolean use_compositing_layer;
	private int ambient_shadow_color = 0;
	private int spot_shadow_color = 0;
	private final Paint[] layer_paint = new Paint[1];

	public RenderNode(String name) {
		impl = android.view.RenderNode.create(name, null);
	}

	public RecordingCanvas beginRecording(int width, int height) {
		recording_canvas = (RecordingCanvas) impl.start(width, height);
		has_display_list = true;
		return recording_canvas;
	}

	public RecordingCanvas beginRecording() {
		return beginRecording(right - left, bottom - top);
	}

	public void endRecording() {
		if (recording_canvas != null) {
			impl.end(recording_canvas);
			recording_canvas = null;
		}
	}

	public void discardDisplayList() {
		impl.discardDisplayList();
		recording_canvas = null;
		has_display_list = false;
	}

	public boolean hasDisplayList() {
		return has_display_list;
	}

	public long getUniqueId() {
		return id;
	}

	/* The underlying view.RenderNode, for canvas draw delegation. */
	public android.view.RenderNode getViewNode() {
		return impl;
	}

	public long getGskNode() {
		return impl.getGskNode();
	}

	public boolean setPosition(int left, int top, int right, int bottom) {
		this.left = left;
		this.top = top;
		this.right = right;
		this.bottom = bottom;
		return impl.setLeftTopRightBottom(left, top, right, bottom);
	}

	public boolean setPosition(Rect position) {
		return setPosition(position.left, position.top, position.right, position.bottom);
	}

	public boolean offsetLeftAndRight(int offset) {
		left += offset;
		right += offset;
		return impl.offsetLeftAndRight(offset);
	}

	public boolean offsetTopAndBottom(int offset) {
		top += offset;
		bottom += offset;
		return impl.offsetTopAndBottom(offset);
	}

	public int getLeft() { return left; }
	public int getTop() { return top; }
	public int getRight() { return right; }
	public int getBottom() { return bottom; }
	public int getWidth() { return right - left; }
	public int getHeight() { return bottom - top; }

	public boolean setClipToBounds(boolean clip) {
		clip_to_bounds = clip;
		return impl.setClipToBounds(clip);
	}

	public boolean getClipToBounds() {
		return clip_to_bounds;
	}

	public boolean setClipToOutline(boolean clip) {
		return impl.setClipToOutline(clip);
	}

	public boolean getClipToOutline() {
		return impl.getClipToOutline();
	}

	public boolean setOutline(Outline outline) {
		return impl.setOutline(outline);
	}

	public boolean setAlpha(float alpha) { return impl.setAlpha(alpha); }
	public float getAlpha() { return impl.getAlpha(); }

	public boolean setScaleX(float scale) { return impl.setScaleX(scale); }
	public float getScaleX() { return impl.getScaleX(); }
	public boolean setScaleY(float scale) { return impl.setScaleY(scale); }
	public float getScaleY() { return impl.getScaleY(); }

	public boolean setTranslationX(float translation) { return impl.setTranslationX(translation); }
	public float getTranslationX() { return impl.getTranslationX(); }
	public boolean setTranslationY(float translation) { return impl.setTranslationY(translation); }
	public float getTranslationY() { return impl.getTranslationY(); }

	public boolean setRotationZ(float rotation) { return impl.setRotation(rotation); }
	public float getRotationZ() { return impl.getRotation(); }
	public boolean setRotationX(float rotation) { return impl.setRotationX(rotation); }
	public float getRotationX() { return impl.getRotationX(); }
	public boolean setRotationY(float rotation) { return impl.setRotationY(rotation); }
	public float getRotationY() { return impl.getRotationY(); }

	public boolean setPivotX(float pivot) { return impl.setPivotX(pivot); }
	public float getPivotX() { return impl.getPivotX(); }
	public boolean setPivotY(float pivot) { return impl.setPivotY(pivot); }
	public float getPivotY() { return impl.getPivotY(); }
	public boolean resetPivot() { return setPivotX(0) & setPivotY(0); }

	public boolean setElevation(float elevation) { return impl.setElevation(elevation); }
	public float getElevation() { return impl.getElevation(); }

	public boolean setCameraDistance(float distance) { return impl.setCameraDistance(distance); }
	public float getCameraDistance() { return impl.getCameraDistance(); }

	public boolean hasOverlappingRendering() { return impl.hasOverlappingRendering(); }
	public boolean setHasOverlappingRendering(boolean overlapping) { return impl.setHasOverlappingRendering(overlapping); }

	public boolean setUseCompositingLayer(boolean use, Paint paint) {
		use_compositing_layer = use;
		layer_paint[0] = paint;
		/* android.view.View's layer constants are not exposed here;
		 * these are the AOSP values (NONE 0, SOFTWARE 1, HARDWARE 2). */
		if (use) {
			impl.setLayerType(2);
			impl.setLayerPaint(paint);
		} else {
			impl.setLayerType(0);
		}
		return true;
	}

	public boolean getUseCompositingLayer() {
		return use_compositing_layer;
	}

	public boolean setAmbientShadowColor(int color) {
		ambient_shadow_color = color;
		return true;
	}

	public int getAmbientShadowColor() {
		return ambient_shadow_color;
	}

	public boolean setSpotShadowColor(int color) {
		spot_shadow_color = color;
		return true;
	}

	public int getSpotShadowColor() {
		return spot_shadow_color;
	}

	public void getMatrix(Matrix matrix) {
		impl.getMatrix(matrix);
	}

	public void getInverseMatrix(Matrix matrix) {
		Matrix forward = new Matrix();
		impl.getMatrix(forward);
		if (!forward.invert(matrix))
			matrix.set(forward);
	}
}
