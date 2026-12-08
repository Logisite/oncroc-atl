package android.graphics;

import android.os.Handler;
import android.os.SystemClock;

/* Destination for camera frames. ATL has no GL texture
 * behind this type: frames arrive as raw buffers from the
 * camera pipeline, updateTexImage decodes/converts the
 * latest one to a Bitmap, and the host TextureView draws
 * it. The texName constructor argument is accepted for
 * API compatibility and otherwise unused. */
public class SurfaceTexture {

	public interface OnFrameAvailableListener {
		void onFrameAvailable(SurfaceTexture surfaceTexture);
	}

	// V4L2 fourccs delivered by the camera pipeline.
	public static final int FOURCC_MJPEG = 0x47504A4D;
	public static final int FOURCC_YUYV = 0x56595559;
	public static final int FOURCC_UYVY = 0x59565955;
	public static final int FOURCC_NV12 = 0x3231564E;
	public static final int FOURCC_NV21 = 0x3132564E;

	private final int texName;
	private OnFrameAvailableListener frameAvailableListener;
	private Handler frameAvailableHandler;
	private android.view.TextureView hostView;
	private boolean released;

	private byte[] pendingFrame;
	private int pendingFourcc;
	private int pendingWidth;
	private int pendingHeight;
	private Bitmap currentBitmap;
	private long timestamp;
	private int defaultWidth;
	private int defaultHeight;

	public SurfaceTexture(int texName) {
		this.texName = texName;
	}

	public void setOnFrameAvailableListener(OnFrameAvailableListener listener) {
		setOnFrameAvailableListener(listener, null);
	}

	public void setOnFrameAvailableListener(OnFrameAvailableListener listener, Handler handler) {
		frameAvailableListener = listener;
		frameAvailableHandler = handler;
	}

	/** Internal: the TextureView hosting this texture. */
	public void setHostView(android.view.TextureView hostView) {
		this.hostView = hostView;
	}

	public void setDefaultBufferSize(int width, int height) {
		defaultWidth = width;
		defaultHeight = height;
	}

	public int getDefaultWidth() {
		return defaultWidth;
	}

	public int getDefaultHeight() {
		return defaultHeight;
	}

	public synchronized Bitmap getCurrentBitmap() {
		return currentBitmap;
	}

	public boolean isReleased() {
		return released;
	}

	/** Pipeline entry point: deposit a raw frame. */
	public synchronized void deliverFrame(int fourcc, int width, int height, byte[] data) {
		if (released || data == null)
			return;
		pendingFrame = data;
		pendingFourcc = fourcc;
		pendingWidth = width;
		pendingHeight = height;
		final OnFrameAvailableListener listener = frameAvailableListener;
		if (listener != null) {
			if (frameAvailableHandler != null) {
				frameAvailableHandler.post(new Runnable() {
					public void run() {
						listener.onFrameAvailable(SurfaceTexture.this);
					}
				});
			} else {
				listener.onFrameAvailable(this);
			}
		}
	}

	public synchronized void updateTexImage() {
		if (released)
			throw new IllegalStateException("SurfaceTexture has been released");
		if (pendingFrame == null)
			return;
		Bitmap converted = convertFrame(pendingFourcc, pendingWidth, pendingHeight, pendingFrame);
		if (converted != null) {
			currentBitmap = converted;
			timestamp = SystemClock.elapsedRealtimeNanos();
		}
		pendingFrame = null;
		if (hostView != null)
			hostView.dispatchSurfaceTextureUpdated();
	}

	public long getTimestamp() {
		return timestamp;
	}

	public void getTransformMatrix(float[] matrix) {
		if (matrix == null || matrix.length < 16)
			throw new IllegalArgumentException("Matrix must have at least 16 elements");
		for (int i = 0; i < 16; i++)
			matrix[i] = 0;
		matrix[0] = 1;
		matrix[5] = 1;
		matrix[10] = 1;
		matrix[15] = 1;
	}

	public synchronized void release() {
		released = true;
		pendingFrame = null;
		currentBitmap = null;
		frameAvailableListener = null;
		if (hostView != null)
			hostView.invalidate();
	}

	public void attachToGLContext(int texName) {
	}

	public void detachFromGLContext() {
	}

	private Bitmap convertFrame(int fourcc, int width, int height, byte[] data) {
		if (width <= 0 || height <= 0 || data == null)
			return null;
		if (fourcc == FOURCC_MJPEG) {
			try {
				return BitmapFactory.decodeByteArray(data, 0, data.length);
			} catch (Exception e) {
				return null;
			}
		}
		int[] pixels = new int[width * height];
		if (fourcc == FOURCC_YUYV) {
			convertYuyv(data, width, height, pixels, false);
		} else if (fourcc == FOURCC_UYVY) {
			convertYuyv(data, width, height, pixels, true);
		} else if (fourcc == FOURCC_NV12) {
			convertNv(data, width, height, pixels, false);
		} else if (fourcc == FOURCC_NV21) {
			convertNv(data, width, height, pixels, true);
		} else {
			return null;
		}
		Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
		if (bitmap == null)
			return null;
		bitmap.setPixels(pixels, 0, width, 0, 0, width, height);
		return bitmap;
	}

	private void convertYuyv(byte[] data, int width, int height, int[] out, boolean uyvy) {
		int pixelIndex = 0;
		for (int i = 0; i + 3 < data.length && pixelIndex < out.length; i += 4) {
			int y0, u, y1, v;
			if (uyvy) {
				u = data[i] & 0xFF;
				y0 = data[i + 1] & 0xFF;
				v = data[i + 2] & 0xFF;
				y1 = data[i + 3] & 0xFF;
			} else {
				y0 = data[i] & 0xFF;
				u = data[i + 1] & 0xFF;
				y1 = data[i + 2] & 0xFF;
				v = data[i + 3] & 0xFF;
			}
			out[pixelIndex++] = yuvToRgb(y0, u, v);
			if (pixelIndex < out.length)
				out[pixelIndex++] = yuvToRgb(y1, u, v);
		}
	}

	private void convertNv(byte[] data, int width, int height, int[] out, boolean vuOrder) {
		int ySize = width * height;
		if (data.length < ySize)
			return;
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int yy = data[y * width + x] & 0xFF;
				int uvIndex = ySize + (y / 2) * width + (x & ~1);
				int u, v;
				if (vuOrder) {
					v = uvIndex < data.length ? data[uvIndex] & 0xFF : 128;
					u = uvIndex + 1 < data.length ? data[uvIndex + 1] & 0xFF : 128;
				} else {
					u = uvIndex < data.length ? data[uvIndex] & 0xFF : 128;
					v = uvIndex + 1 < data.length ? data[uvIndex + 1] & 0xFF : 128;
				}
				out[y * width + x] = yuvToRgb(yy, u, v);
			}
		}
	}

	private int yuvToRgb(int y, int u, int v) {
		int c = Math.max(0, y - 16);
		int d = u - 128;
		int e = v - 128;
		int r = clamp255((298 * c + 409 * e + 128) >> 8);
		int g = clamp255((298 * c - 100 * d - 208 * e + 128) >> 8);
		int b = clamp255((298 * c + 516 * d + 128) >> 8);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	private int clamp255(int value) {
		return value < 0 ? 0 : (value > 255 ? 255 : value);
	}
}
