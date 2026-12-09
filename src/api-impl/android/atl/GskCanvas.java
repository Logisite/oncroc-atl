package android.atl;

import android.atl.annotation.Export;
import android.graphics.*;
import android.view.DisplayListCanvas;
import android.view.RenderNode;
import java.util.Arrays;
import java.util.Stack;

/**
 * GskCanvas:
 *   - implements Canvas for onscreen rendering inside GTKs snapshot function
 */
public class GskCanvas extends RecordingCanvas {
	public long snapshot;
	private int[] push_history = null;
	private Stack<Matrix> state_stack = new Stack<>();

	private static Paint default_paint = new Paint();

	@Export
	public GskCanvas(long snapshot) {
		this.snapshot = snapshot;
		state_stack.push(new Matrix());
	}

	@Override
	public int save() {
		native_save(snapshot);
		state_stack.push(new Matrix(state_stack.peek()));
		return getSaveCount() - 1;
	}

	@Override
	public void restore() {
		int save_count = getSaveCount();
		if (save_count <= 1)
			throw new IllegalStateException("No more saves to restore");
		if (push_history != null && push_history.length > save_count && push_history[save_count] > 0) {
			native_pop(snapshot, push_history[save_count]);
			push_history[save_count] = 0;
		}
		state_stack.pop();
		native_restore(snapshot);
	}

	@Override
	public int getSaveCount() {
		return state_stack.size();
	}

	@Override
	public void translate(float dx, float dy) {
		native_translate(snapshot, dx, dy);
		state_stack.peek().preTranslate(dx, dy);
	}

	@Override
	public void rotate(float degrees) {
		native_rotate(snapshot, degrees);
		state_stack.peek().preRotate(degrees);
	}

	@Override
	public void scale(float sx, float sy) {
		native_scale(snapshot, sx, sy);
		state_stack.peek().preScale(sx, sy);
	}

	@Override
	public void concat(Matrix matrix) {
		if (matrix != null) {
			native_concat(snapshot, matrix.native_instance);
			state_stack.peek().preConcat(matrix);
		}
	}

	@Override
	public void getMatrix(Matrix matrix) {
		matrix.set(state_stack.peek());
	}

	@Override
	public boolean clipRect(float left, float top, float right, float bottom) {
		native_clipRect(snapshot, left, top, right, bottom);
		int save_count = getSaveCount();
		if (push_history == null)
			push_history = new int[save_count + 1];
		else if (push_history.length <= save_count)
			push_history = Arrays.copyOf(push_history, save_count + 1);
		push_history[save_count]++;
		return right > left && bottom > top;
	}

	@Override
	public boolean clipPath(Path path) {
		native_clipPath(snapshot, path.getGskPath(), path.getFillType().fill_rule);
		int save_count = getSaveCount();
		if (push_history == null)
			push_history = new int[save_count + 1];
		else if (push_history.length <= save_count)
			push_history = Arrays.copyOf(push_history, save_count + 1);
		push_history[save_count]++;
		RectF bounds = new RectF();
		path.computeBounds(bounds, true);
		return !bounds.isEmpty();
	}

	private void recordPush() {
		int save_count = getSaveCount();
		if (push_history == null)
			push_history = new int[save_count + 1];
		else if (push_history.length <= save_count)
			push_history = Arrays.copyOf(push_history, save_count + 1);
		push_history[save_count]++;
	}

	@Override
	public boolean clipPath(Path path, Region.Op op) {
		if (op == Region.Op.DIFFERENCE) {
			native_clipPathDifference(snapshot, path.getGskPath(), path.getFillType().fill_rule);
			recordPush();
			return true;
		}
		// INTERSECT is the mask path above; UNION, XOR,
		// REVERSE_DIFFERENCE and REPLACE have no snapshot
		// equivalent and degrade to INTERSECT.
		return clipPath(path);
	}

	@Override
	public boolean clipOutRect(float left, float top, float right, float bottom) {
		if (right <= left || bottom <= top)
			return true;
		Path rect = new Path();
		rect.addRect(left, top, right, bottom, Path.Direction.CW);
		native_clipPathDifference(snapshot, rect.getGskPath(), Path.FillType.WINDING.fill_rule);
		recordPush();
		return true;
	}

	@Override
	public boolean clipOutPath(Path path) {
		if (path == null)
			return false;
		native_clipPathDifference(snapshot, path.getGskPath(), path.getFillType().fill_rule);
		recordPush();
		return true;
	}

	@Override
	public int saveLayer(RectF bounds, Paint paint, int flags) {
		int count = save();
		if (paint != null && paint.getAlpha() < 255) {
			native_pushOpacity(snapshot, paint.getAlpha() / 255.0f);
			recordPush();
		}
		if (bounds != null)
			clipRect(bounds.left, bounds.top, bounds.right, bounds.bottom);
		return count;
	}

	@Override
	public int saveLayer(float left, float top, float right, float bottom, Paint paint) {
		return saveLayer(new RectF(left, top, right, bottom), paint, 0);
	}

	@Override
	public void drawBitmap(Bitmap bitmap, Rect src, Rect dst, Paint paint) {
		if (src == null)
			native_drawBitmap(snapshot, bitmap.getTexture(), dst.left, dst.top, dst.width(), dst.height(), paint != null ? paint.paint : default_paint.paint);
		else
			native_drawBitmap(snapshot, bitmap.getTexture(), dst.left, dst.top, dst.width(), dst.height(), src.left, src.top, src.width(), src.height(), paint != null ? paint.paint : default_paint.paint);
	}

	private void drawPathWithBlur(Path path, Paint paint) {
		boolean blur = push_blur(paint);
		native_drawPath(snapshot, path.getGskPath(), path.getFillType().fill_rule, paint != null ? paint.paint : default_paint.paint);
		if (blur)
			native_pop(snapshot, 1);
	}

	@Override
	public void drawPath(Path path, Paint paint) {
		if (path == null)
			return;
		if (push_xfermode(paint)) {
			/* A composite needs two images: the mask limits the
			 * region, the child is composited with the background
			 * using the Porter/Duff operator. Both are this draw. */
			drawPathWithBlur(path, createMaskPaint(paint));
			native_pop(snapshot, 1);
			drawPathWithBlur(path, paint);
			native_pop(snapshot, 1);
		} else {
			drawPathWithBlur(path, paint);
		}
	}

	private void drawRectWithBlur(float left, float top, float right, float bottom, Paint paint) {
		boolean blur = push_blur(paint);
		native_drawRect(snapshot, left, top, right, bottom, paint != null ? paint.paint : default_paint.paint);
		if (blur)
			native_pop(snapshot, 1);
	}

	@Override
	public void drawRect(float left, float top, float right, float bottom, Paint paint) {
		if (push_xfermode(paint)) {
			drawRectWithBlur(left, top, right, bottom, createMaskPaint(paint));
			native_pop(snapshot, 1);
			drawRectWithBlur(left, top, right, bottom, paint);
			native_pop(snapshot, 1);
		} else {
			drawRectWithBlur(left, top, right, bottom, paint);
		}
	}

	@Override
	public void drawText(String text, float x, float y, Paint paint) {
		if (text == null) {
			new Exception("drawText: text is null; stack trace:").printStackTrace();
			return;
		}
		native_drawText(snapshot, text, x, y, paint != null ? paint.paint : default_paint.paint);
	}

	@Override
	public void drawLine(float startX, float startY, float stopX, float stopY, Paint paint) {
		native_drawLine(snapshot, startX, startY, stopX, stopY, paint != null ? paint.paint : default_paint.paint);
	}

	@Override
	public void drawLines(float[] points, int offset, int count, Paint paint) {
		if (offset + count < 0 /* overflow */ || offset + count > points.length)
			throw new ArrayIndexOutOfBoundsException();
		native_drawLines(snapshot, points, offset, count, paint != null ? paint.paint : default_paint.paint);
	}

	private void drawRoundRectWithBlur(float left, float top, float right, float bottom, float rx, float ry, Paint paint) {
		boolean blur = push_blur(paint);
		native_drawRoundRect(snapshot, left, top, right, bottom, rx, ry, paint != null ? paint.paint : default_paint.paint);
		if (blur)
			native_pop(snapshot, 1);
	}

	@Override
	public void drawRoundRect(float left, float top, float right, float bottom, float rx, float ry, Paint paint) {
		if (push_xfermode(paint)) {
			drawRoundRectWithBlur(left, top, right, bottom, rx, ry, createMaskPaint(paint));
			native_pop(snapshot, 1);
			drawRoundRectWithBlur(left, top, right, bottom, rx, ry, paint);
			native_pop(snapshot, 1);
		} else {
			drawRoundRectWithBlur(left, top, right, bottom, rx, ry, paint);
		}
	}

	@Override
	public void drawCircle(float cx, float cy, float radius, Paint paint) {
		drawRoundRect(cx - radius, cy - radius, cx + radius, cy + radius, radius, radius, paint);
	}

	@Override
	public void drawOval(float left, float top, float right, float bottom, Paint paint) {
		drawRoundRect(left, top, right, bottom, (right - left) / 2, (bottom - top) / 2, paint);
	}

	@Override
	public void drawRenderNode(RenderNode node) {
		native_drawRenderNode(snapshot, node.getGskNode());
	}

	@Override
	public void drawRenderNode(android.graphics.RenderNode node) {
		/* Route through the view.RenderNode overload so the
		 * display-list child tracking in RenderNode.start()
		 * still sees it and patch updates keep working. */
		drawRenderNode(node.getViewNode());
	}

	private boolean push_blur(Paint paint) {
		if (paint == null)
			return false;
		MaskFilter filter = paint.getMaskFilter();
		if (!(filter instanceof BlurMaskFilter))
			return false;
		float radius = ((BlurMaskFilter)filter).getRadius();
		if (radius <= 0)
			return false;
		/* Android's BlurMaskFilter radius is not a sigma; it converts
		 * as radius * 0.57735 + 0.5, and GSK blurs by sigma. */
		native_pushBlur(snapshot, radius * 0.57735f + 0.5f);
		return true;
	}

	private boolean push_xfermode(Paint paint) {
		if (paint == null)
			return false;
		Xfermode xfermode = paint.getXfermode();
		if (!(xfermode instanceof PorterDuffXfermode))
			return false;
		return native_push_xfermode(snapshot, ((PorterDuffXfermode)xfermode).getMode());
	}

	private Paint createMaskPaint(Paint paint) {
		/* The mask only limits the region where the composite applies,
		 * so it is the same geometry at full alpha without a color
		 * filter. Cloning keeps stroke, path effect and shader intact. */
		Paint mask = new Paint(paint);
		mask.setAlpha(255);
		mask.setColorFilter(null);
		mask.setMaskFilter(paint.getMaskFilter());
		return mask;
	}

	protected native void native_drawBitmap(long snapshot, long texture, int x, int y, int width, int height, long paint);
	protected native void native_drawBitmap(long snapshot, long texture, int x, int y, int width, int height, int src_x, int src_y, int src_width, int src_height, long paint);
	protected native void native_drawRect(long snapshot, float left, float top, float right, float bottom, long paint);
	protected native void native_drawPath(long snapshot, long path, int fill_rule, long paint);
	protected native void native_translate(long snapshot, float dx, float dy);
	protected native void native_rotate(long snapshot, float degrees);
	protected native void native_save(long snapshot);
	protected native void native_restore(long snapshot);
	protected native void native_drawLine(long snapshot, float startX, float startY, float stopX, float stopY, long paint);
	protected native void native_drawLines(long snapshot, float[] points, int offset, int count, long paint);
	protected native void native_drawText(long snapshot, String text, float x, float y, long paint);
	protected native void native_drawRoundRect(long snapshot, float left, float top, float right, float bottom, float rx, float ry, long paint);
	protected native void native_scale(long snapshot, float sx, float sy);
	protected native void native_concat(long snapshot, long matrix);
	protected native void native_clipRect(long snapshot, float left, float top, float right, float bottom);
	protected native void native_clipPath(long snapshot, long path, int fill_rule);
	protected native void native_clipPathDifference(long snapshot, long path, int fill_rule);
	protected native void native_pushOpacity(long snapshot, float alpha);
	protected native boolean native_push_xfermode(long snapshot, int mode);
	protected native void native_pushBlur(long snapshot, float radius);
	protected native void native_pop(long snapshot, int pop_count);
	protected native void native_drawRenderNode(long snapshot, long render_node);
}
