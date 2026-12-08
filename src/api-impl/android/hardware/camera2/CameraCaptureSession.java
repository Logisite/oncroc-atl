package android.hardware.camera2;

import android.os.Handler;
import android.view.Surface;
import java.util.List;

/* A configured capture session. ATL has no frame pipeline
 * yet, so configuration always reports failure through
 * StateCallback.onConfigureFailed instead of pretending
 * frames will flow (see the camera parity ticket). */
public abstract class CameraCaptureSession {

	public static abstract class StateCallback {
		public abstract void onConfigured(CameraCaptureSession session);

		public abstract void onConfigureFailed(CameraCaptureSession session);

		public void onClosed(CameraCaptureSession session) {
		}

		public void onReady(CameraCaptureSession session) {
			onConfigured(session);
		}

		public void onActiveSelectionUpdatesEnabled(CameraCaptureSession session) {
		}

		public void onActiveSelectionUpdatesDisabled(CameraCaptureSession session) {
		}
	}

	public abstract int setSingleRepeatingRequest(CaptureRequest request,
	                                              CameraCaptureSession.CaptureCallback listener,
	                                              Handler handler) throws CameraAccessException;

	public abstract int setRepeatingRequest(CaptureRequest request,
	                                        CameraCaptureSession.CaptureCallback listener,
	                                        Handler handler) throws CameraAccessException;

	public abstract int capture(CaptureRequest request,
	                            CameraCaptureSession.CaptureCallback listener,
	                            Handler handler) throws CameraAccessException;

	public abstract boolean stopRepeating();

	public abstract void abortCaptures() throws CameraAccessException;

	public abstract void close();

	public abstract Surface getInputSurface();

	public abstract int getCaptureSequenceId();

	public abstract int getRepeatingRequestId();

	public static abstract class CaptureCallback {
		public void onCaptureStarted(CameraCaptureSession session, CaptureRequest request,
		                             long timestamp, long frameNumber) {
		}

		public void onCaptureProgressed(CameraCaptureSession session, CaptureRequest request,
		                                TotalCaptureResult partialResult) {
		}

		public void onCaptureCompleted(CameraCaptureSession session, CaptureRequest request,
		                               TotalCaptureResult result) {
		}

		public void onCaptureFailed(CameraCaptureSession session, CaptureRequest request,
		                            CaptureFailure failure) {
		}

		public void onCaptureSequenceCompleted(CameraCaptureSession session,
		                                       int sequenceId, long frameNumber) {
		}

		public void onCaptureSequenceAborted(CameraCaptureSession session, int sequenceId) {
		}

		public void onCaptureBufferLost(CameraCaptureSession session, CaptureRequest request,
		                                Surface target, long frameNumber) {
		}
	}
}
