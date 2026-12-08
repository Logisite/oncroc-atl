package android.media;

import android.graphics.Rect;
import java.nio.ByteBuffer;

/* A frame buffer handed to apps by ImageReader. */
public abstract class Image implements AutoCloseable {

	public static abstract class Plane {
		public abstract int getRowStride();

		public abstract int getPixelStride();

		public abstract ByteBuffer getBuffer();
	}

	private Rect cropRect = new Rect();
	private int dataSpace;
	private long timestamp;

	protected Image() {
	}

	@Override
	public abstract void close();

	public abstract int getFormat();

	public abstract int getWidth();

	public abstract int getHeight();

	public abstract Plane[] getPlanes();

	public long getTimestamp() {
		return timestamp;
	}

	public void setTimestamp(long timestamp) {
		this.timestamp = timestamp;
	}

	public Rect getCropRect() {
		return cropRect;
	}

	public void setCropRect(Rect cropRect) {
		this.cropRect = cropRect != null ? cropRect : new Rect();
	}

	public int getDataSpace() {
		return dataSpace;
	}

	public void setDataSpace(int dataSpace) {
		this.dataSpace = dataSpace;
	}

}
