package android.view;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.util.AttributeSet;

/* Hosts a SurfaceTexture: frames converted by
 * SurfaceTexture.updateTexImage become the current bitmap
 * drawn here. There is no GL texture behind the scenes in
 * ATL; the drawing widget renders the bitmap directly. */
public class TextureView extends View {

	public interface SurfaceTextureListener {
		void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height);

		void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height);

		boolean onSurfaceTextureDestroyed(SurfaceTexture surface);

		void onSurfaceTextureUpdated(SurfaceTexture surface);
	}

	private SurfaceTextureListener surfaceTextureListener;
	private SurfaceTexture surfaceTexture;
	private boolean opaque = true;
	private final Paint bitmapPaint = new Paint();

	public TextureView(Context context) {
		super(context);
	}

	public TextureView(Context context, AttributeSet attributeSet) {
		super(context, attributeSet);
	}

	public void setSurfaceTextureListener(SurfaceTextureListener listener) {
		surfaceTextureListener = listener;
		if (listener != null && surfaceTexture != null && isAvailable()) {
			listener.onSurfaceTextureAvailable(surfaceTexture,
				surfaceTexture.getDefaultWidth(), surfaceTexture.getDefaultHeight());
		}
	}

	public SurfaceTextureListener getSurfaceTextureListener() {
		return surfaceTextureListener;
	}

	public SurfaceTexture getSurfaceTexture() {
		if (surfaceTexture == null) {
			surfaceTexture = new SurfaceTexture(0);
			surfaceTexture.setHostView(this);
		}
		return surfaceTexture;
	}

	public boolean isAvailable() {
		return surfaceTexture != null && !surfaceTexture.isReleased();
	}

	public void setOpaque(boolean opaque) {
		this.opaque = opaque;
	}

	public boolean isOpaque() {
		return opaque;
	}

	public Bitmap getBitmap() {
		return surfaceTexture != null ? surfaceTexture.getCurrentBitmap() : null;
	}

	public Bitmap getBitmap(int width, int height) {
		Bitmap current = getBitmap();
		if (current == null)
			return null;
		if (current.getWidth() == width && current.getHeight() == height)
			return current;
		return Bitmap.createScaledBitmap(current, width, height, false);
	}

	/** Internal: SurfaceTexture.updateTexImage landed a frame. */
	public void dispatchSurfaceTextureUpdated() {
		if (surfaceTextureListener != null && surfaceTexture != null)
			surfaceTextureListener.onSurfaceTextureUpdated(surfaceTexture);
		invalidate();
	}

	@Override
	protected void onSizeChanged(int w, int h, int oldw, int oldh) {
		super.onSizeChanged(w, h, oldw, oldh);
		if (surfaceTextureListener != null && surfaceTexture != null && isAvailable())
			surfaceTextureListener.onSurfaceTextureSizeChanged(surfaceTexture, w, h);
	}

	@Override
	public void onDraw(Canvas canvas) {
		Bitmap frame = surfaceTexture != null ? surfaceTexture.getCurrentBitmap() : null;
		if (frame != null) {
			Rect dst = new Rect(0, 0, getWidth(), getHeight());
			canvas.drawBitmap(frame, null, dst, bitmapPaint);
		} else {
			super.onDraw(canvas);
		}
	}
}
