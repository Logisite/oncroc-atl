package android.view;

import android.graphics.SurfaceTexture;

public class Surface {
	public long widget;

	private SurfaceTexture texture;

	public Surface() {}

	public Surface(SurfaceTexture surfaceTexture) {
		this.texture = surfaceTexture;
	}

	/** Internal: the texture backing this surface, if any. */
	public SurfaceTexture getTexture() {
		return texture;
	}

	public boolean isValid() {
		return widget != 0;
	}

	public void release() {}
}
