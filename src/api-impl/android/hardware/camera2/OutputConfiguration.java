package android.hardware.camera2;

import android.view.Surface;

/* One output stream of a capture session. */
public final class OutputConfiguration {

	private final Surface surface;
	private int streamUseCase;

	public OutputConfiguration(Surface surface) {
		if (surface == null)
			throw new NullPointerException("surface must not be null");
		this.surface = surface;
	}

	public Surface getSurface() {
		return surface;
	}

	public void setStreamUseCase(int streamUseCase) {
		this.streamUseCase = streamUseCase;
	}

	public int getStreamUseCase() {
		return streamUseCase;
	}
}
