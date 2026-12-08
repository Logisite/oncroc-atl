package android.hardware.camera2;

import android.os.Handler;
import android.view.Surface;
import java.util.List;

/* An opened camera device backed by a real V4L2 fd.
 * Capture sessions currently always fail configuration:
 * there is no frame pipeline yet, and reporting a fake
 * success would hang apps waiting for frames. The preview
 * pipeline (GStreamer capture into TextureView) is the
 * next camera chunk. */
public final class CameraDevice {

	public static final int TEMPLATE_PREVIEW = 1;
	public static final int TEMPLATE_STILL_CAPTURE = 2;
	public static final int TEMPLATE_VIDEO_RECORD = 3;
	public static final int TEMPLATE_VIDEO_SNAPSHOT = 4;
	public static final int TEMPLATE_ZERO_SHUTTER_LAG = 5;
	public static final int TEMPLATE_MANUAL = 6;

	public static abstract class StateCallback {
		public abstract void onOpened(CameraDevice camera);

		public abstract void onDisconnected(CameraDevice camera);

		public abstract void onError(CameraDevice camera, int error);

		public void onClosed(CameraDevice camera) {
		}

		public void onOpenedActiveCamera(CameraDevice camera) {
			onOpened(camera);
		}
	}

	private final String id;
	private final int fd;
	private final Handler callbackHandler;
	private final StateCallback stateCallback;
	private boolean closed;

	CameraDevice(String id, int fd, StateCallback callback, Handler handler) {
		this.id = id;
		this.fd = fd;
		this.stateCallback = callback;
		this.callbackHandler = handler != null ? handler : new Handler();
	}

	public String getId() {
		return id;
	}

	public void close() {
		synchronized (this) {
			if (closed)
				return;
			closed = true;
		}
		CameraManager.nativeCloseCamera(fd);
		if (stateCallback != null) {
			callbackHandler.post(new Runnable() {
				public void run() {
					stateCallback.onClosed(CameraDevice.this);
				}
			});
		}
	}

	public CaptureRequest.Builder createCaptureRequest(int templateType)
	        throws CameraAccessException {
		synchronized (this) {
			if (closed)
				throw new CameraAccessException(
					"CameraDevice has been closed", CameraAccessException.CAMERA_DISCONNECTED);
		}
		return new CaptureRequest.Builder(this, templateType);
	}

	public void createCaptureSession(List<Surface> outputs,
	                                 final CameraCaptureSession.StateCallback callback,
	                                 Handler handler) throws CameraAccessException {
		synchronized (this) {
			if (closed)
				throw new CameraAccessException(
					"CameraDevice has been closed", CameraAccessException.CAMERA_DISCONNECTED);
		}
		final CameraCaptureSession session =
			new FailingCaptureSession(this, outputs);
		Handler target = handler != null ? handler : callbackHandler;
		target.post(new Runnable() {
			public void run() {
				callback.onConfigureFailed(session);
			}
		});
	}

	private static final class FailingCaptureSession extends CameraCaptureSession {
		private final CameraDevice device;

		FailingCaptureSession(CameraDevice device, List<Surface> outputs) {
			this.device = device;
		}

		@Override
		public int setSingleRepeatingRequest(CaptureRequest request, CaptureCallback listener,
		                                     Handler handler) throws CameraAccessException {
			throw new CameraAccessException("Capture session not configured",
				CameraAccessException.CAMERA_ERROR);
		}

		@Override
		public int setRepeatingRequest(CaptureRequest request, CaptureCallback listener,
		                               Handler handler) throws CameraAccessException {
			throw new CameraAccessException("Capture session not configured",
				CameraAccessException.CAMERA_ERROR);
		}

		@Override
		public int capture(CaptureRequest request, CaptureCallback listener, Handler handler)
		        throws CameraAccessException {
			throw new CameraAccessException("Capture session not configured",
				CameraAccessException.CAMERA_ERROR);
		}

		@Override
		public boolean stopRepeating() {
			return false;
		}

		@Override
		public void abortCaptures() {
		}

		@Override
		public void close() {
		}

		@Override
		public Surface getInputSurface() {
			return null;
		}

		@Override
		public int getCaptureSequenceId() {
			return 0;
		}

		@Override
		public int getRepeatingRequestId() {
			return 0;
		}

		CameraDevice device() {
			return device;
		}
	}
}
