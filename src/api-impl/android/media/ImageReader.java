package android.media;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.os.Handler;
import android.view.Surface;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;

/* Queue of camera frames for still capture. Frames arrive
 * from the camera pipeline (deliverFrame) in the device's
 * native pixel format and are converted to the reader's
 * format planes here: JPEG passes through as one plane;
 * YUV_420_888 gets Y/U/V planes extracted from NV12/NV21/
 * YUYV frames, or converted from decoded JPEG pixels. */
public class ImageReader implements AutoCloseable {

	public interface OnImageAvailableListener {
		void onImageAvailable(ImageReader reader);
	}

	public static final class Builder {
		private int width;
		private int height;
		private int imageFormat;
		private int maxImages = 1;
		private long usage;

		public Builder(int width, int height, int imageFormat, int maxImages) {
			this.width = width;
			this.height = height;
			this.imageFormat = imageFormat;
			this.maxImages = maxImages;
		}

		public Builder setWidth(int width) {
			this.width = width;
			return this;
		}

		public Builder setHeight(int height) {
			this.height = height;
			return this;
		}

		public Builder setImageFormat(int imageFormat) {
			this.imageFormat = imageFormat;
			return this;
		}

		public Builder setMaxImages(int maxImages) {
			this.maxImages = maxImages;
			return this;
		}

		public Builder setUsage(long usage) {
			this.usage = usage;
			return this;
		}

		public ImageReader build() {
			return new ImageReader(width, height, imageFormat, maxImages, usage);
		}
	}

	private final int width;
	private final int height;
	private final int imageFormat;
	private final int maxImages;
	private final long usage;
	private final Surface surface;
	private final Deque<Image> queue = new ArrayDeque<Image>();
	private OnImageAvailableListener listener;
	private Handler listenerHandler;
	private boolean closed;

	private ImageReader(int width, int height, int imageFormat, int maxImages, long usage) {
		this.width = width;
		this.height = height;
		this.imageFormat = imageFormat;
		this.maxImages = Math.max(1, maxImages);
		this.usage = usage;
		surface = new Surface();
		surface.setImageReader(this);
	}

	public static ImageReader newInstance(int width, int height, int format, int maxImages) {
		return new ImageReader(width, height, format, maxImages, 0);
	}

	public static ImageReader newInstance(int width, int height, int format, int maxImages,
	                                      long usage) {
		return new ImageReader(width, height, format, maxImages, usage);
	}

	public Surface getSurface() {
		return surface;
	}

	public int getWidth() {
		return width;
	}

	public int getHeight() {
		return height;
	}

	public int getImageFormat() {
		return imageFormat;
	}

	public int getMaxImages() {
		return maxImages;
	}

	public long getUsage() {
		return usage;
	}

	public int getDataSpace() {
		return 0;
	}

	public int getHardwareBufferFormat() {
		return 0;
	}

	public void setOnImageAvailableListener(OnImageAvailableListener listener, Handler handler) {
		this.listener = listener;
		this.listenerHandler = handler;
	}

	public Image acquireLatestImage() {
		synchronized (queue) {
			Image latest = null;
			while (latest == null && !queue.isEmpty())
				latest = queue.pollLast();
			while (!queue.isEmpty())
				queue.pollFirst().close();
			return latest;
		}
	}

	public Image acquireNextImage() {
		synchronized (queue) {
			return queue.pollFirst();
		}
	}

	public void discardFreeBuffers() {
		synchronized (queue) {
			while (!queue.isEmpty())
				queue.pollFirst().close();
		}
	}

	@Override
	public void close() {
		closed = true;
		discardFreeBuffers();
		listener = null;
		listenerHandler = null;
	}

	public boolean isClosed() {
		return closed;
	}

	/** Pipeline entry point: deposit one frame. */
	public void deliverFrame(int fourcc, int frameWidth, int frameHeight, byte[] data,
	                         long timestampNanos) {
		if (closed || data == null)
			return;
		Image image = toImage(fourcc, frameWidth, frameHeight, data, timestampNanos);
		if (image == null)
			return;
		synchronized (queue) {
			while (queue.size() >= maxImages)
				queue.pollFirst().close();
			queue.addLast(image);
		}
		final OnImageAvailableListener current = listener;
		if (current != null) {
			if (listenerHandler != null) {
				listenerHandler.post(new Runnable() {
					public void run() {
						current.onImageAvailable(ImageReader.this);
					}
				});
			} else {
				current.onImageAvailable(this);
			}
		}
	}

	private Image toImage(int fourcc, int w, int h, byte[] data, long timestampNanos) {
		if (imageFormat == ImageFormat.JPEG) {
			if (fourcc == android.graphics.SurfaceTexture.FOURCC_MJPEG) {
				return new ReaderImage(w, h, ImageFormat.JPEG, timestampNanos,
					new Image.Plane[] {new BufferPlane(data, data.length, 1)});
			}
			Bitmap bitmap = decodeToBitmap(fourcc, w, h, data);
			if (bitmap == null)
				return null;
			byte[] jpegBytes = encodeJpeg(bitmap);
			if (jpegBytes == null)
				return null;
			return new ReaderImage(w, h, ImageFormat.JPEG, timestampNanos,
				new Image.Plane[] {new BufferPlane(jpegBytes, jpegBytes.length, 1)});
		}
		if (imageFormat == ImageFormat.YUV_420_888) {
			byte[][] planes = extractYuvPlanes(fourcc, w, h, data);
			if (planes == null)
				return null;
			return new ReaderImage(w, h, ImageFormat.YUV_420_888, timestampNanos,
				new Image.Plane[] {
					new BufferPlane(planes[0], w, 1),
					new BufferPlane(planes[1], w / 2, 2),
					new BufferPlane(planes[2], w / 2, 2),
				});
		}
		return null;
	}

	private Bitmap decodeToBitmap(int fourcc, int w, int h, byte[] data) {
		if (fourcc == android.graphics.SurfaceTexture.FOURCC_MJPEG) {
			try {
				return BitmapFactory.decodeByteArray(data, 0, data.length);
			} catch (Exception e) {
				return null;
			}
		}
		// Reuse SurfaceTexture's conversion by depositing into
		// a scratch texture and reading its bitmap back.
		android.graphics.SurfaceTexture scratch = new android.graphics.SurfaceTexture(0);
		scratch.deliverFrame(fourcc, w, h, data);
		scratch.updateTexImage();
		Bitmap bitmap = scratch.getCurrentBitmap();
		scratch.release();
		return bitmap;
	}

	private byte[] encodeJpeg(Bitmap bitmap) {
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		try {
			bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out);
		} catch (Exception e) {
			return null;
		}
		return out.toByteArray();
	}

	private byte[][] extractYuvPlanes(int fourcc, int w, int h, byte[] data) {
		int ySize = w * h;
		int uvW = w / 2;
		int uvH = h / 2;
		byte[] yPlane = new byte[ySize];
		byte[] uPlane = new byte[uvW * uvH];
		byte[] vPlane = new byte[uvW * uvH];
		if (fourcc == android.graphics.SurfaceTexture.FOURCC_NV12
		        || fourcc == android.graphics.SurfaceTexture.FOURCC_NV21) {
			if (data.length < ySize + uvW * uvH * 2)
				return null;
			System.arraycopy(data, 0, yPlane, 0, ySize);
			boolean vuOrder = fourcc == android.graphics.SurfaceTexture.FOURCC_NV21;
			for (int i = 0; i < uvW * uvH; i++) {
				byte first = data[ySize + i * 2];
				byte second = data[ySize + i * 2 + 1];
				if (vuOrder) {
					vPlane[i] = first;
					uPlane[i] = second;
				} else {
					uPlane[i] = first;
					vPlane[i] = second;
				}
			}
			return new byte[][] {yPlane, uPlane, vPlane};
		}
		Bitmap bitmap = decodeToBitmap(fourcc, w, h, data);
		if (bitmap == null)
			return null;
		int[] pixels = new int[w * h];
		bitmap.getPixels(pixels, 0, w, 0, 0, w, h);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int argb = pixels[y * w + x];
				int r = (argb >> 16) & 0xFF;
				int g = (argb >> 8) & 0xFF;
				int b = argb & 0xFF;
				yPlane[y * w + x] = (byte) clamp255((66 * r + 129 * g + 25 * b + 128 >> 8) + 16);
				if ((x & 1) == 0 && (y & 1) == 0) {
					int idx = (y / 2) * uvW + x / 2;
					uPlane[idx] = (byte) clamp255((-38 * r - 74 * g + 112 * b + 128 >> 8) + 128);
					vPlane[idx] = (byte) clamp255((112 * r - 94 * g - 18 * b + 128 >> 8) + 128);
				}
			}
		}
		return new byte[][] {yPlane, uPlane, vPlane};
	}

	private int clamp255(int value) {
		return value < 0 ? 0 : (value > 255 ? 255 : value);
	}

	private static final class BufferPlane extends Image.Plane {
		private final ByteBuffer buffer;
		private final int rowStride;
		private final int pixelStride;

		BufferPlane(byte[] data, int rowStride, int pixelStride) {
			this.buffer = ByteBuffer.wrap(data);
			this.rowStride = rowStride;
			this.pixelStride = pixelStride;
		}

		@Override
		public int getRowStride() {
			return rowStride;
		}

		@Override
		public int getPixelStride() {
			return pixelStride;
		}

		@Override
		public ByteBuffer getBuffer() {
			return buffer.duplicate();
		}
	}

	private static final class ReaderImage extends Image {
		private final int width;
		private final int height;
		private final int format;
		private final Plane[] planes;
		private boolean closedImage;

		ReaderImage(int width, int height, int format, long timestamp, Plane[] planes) {
			this.width = width;
			this.height = height;
			this.format = format;
			this.planes = planes;
			setTimestamp(timestamp);
		}

		@Override
		public void close() {
			closedImage = true;
		}

		boolean isClosedImage() {
			return closedImage;
		}

		@Override
		public int getFormat() {
			return format;
		}

		@Override
		public int getWidth() {
			return width;
		}

		@Override
		public int getHeight() {
			return height;
		}

		@Override
		public Plane[] getPlanes() {
			return planes;
		}
	}
}
