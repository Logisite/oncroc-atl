package android.view;

import android.graphics.SurfaceTexture;

public class Surface {
	public long widget;

	private SurfaceTexture texture;
	private android.media.ImageReader imageReader;

	public Surface() {}

	public Surface(SurfaceTexture surfaceTexture) {
		this.texture = surfaceTexture;
	}

	/** Internal: the texture backing this surface, if any. */
	public SurfaceTexture getTexture() {
		return texture;
	}

	/** Internal: the reader backing this surface, if any. */
	public void setImageReader(android.media.ImageReader imageReader) {
		this.imageReader = imageReader;
	}

	public android.media.ImageReader getImageReader() {
		return imageReader;
	}

	public boolean isValid() {
		return widget != 0;
	}

	public void release() {}
}
