package android.hardware.camera2;

import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Size;
import android.view.Surface;
import java.util.ArrayList;
import java.util.List;

/* An opened camera device backed by a real V4L2 fd.
 * Sessions with a SurfaceTexture output stream real frames
 * (V4L2 mmap dequeue on a pipeline thread into the
 * texture). Sessions without a texture surface, or when
 * the device cannot be put into streaming mode, report
 * onConfigureFailed honestly. One active session at a time
 * is supported; a second configure attempt fails. */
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

	private static final int FOURCC_MJPEG = 0x47504A4D;
	private static final int FOURCC_YUYV = 0x56595559;

	private final String id;
	private final int fd;
	private final Handler callbackHandler;
	private final StateCallback stateCallback;
	private boolean closed;
	private RealSession activeSession;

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
		RealSession session;
		synchronized (this) {
			if (closed)
				return;
			closed = true;
			session = activeSession;
			activeSession = null;
		}
		if (session != null)
			session.stopPipeline();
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
		final Handler target = handler != null ? handler : callbackHandler;
		SurfaceTexture texture = null;
		for (Surface surface : outputs) {
			if (surface != null && surface.getTexture() != null) {
				texture = surface.getTexture();
				break;
			}
		}
		final RealSession session = new RealSession(texture);
		if (texture == null || activeSession != null) {
			postConfigureFailed(session, callback, target);
			return;
		}
		int[] chosen = chooseStreamFormat(texture);
		if (chosen == null) {
			postConfigureFailed(session, callback, target);
			return;
		}
		int[] started = CameraManager.nativeStreamOn(fd, chosen[0], chosen[1], chosen[2]);
		if (started == null || started[0] != 0) {
			postConfigureFailed(session, callback, target);
			return;
		}
		session.configure(texture, started[1], started[2], started[3]);
		synchronized (this) {
			if (closed) {
				session.stopPipeline();
				return;
			}
			activeSession = session;
		}
		target.post(new Runnable() {
			public void run() {
				callback.onConfigured(session);
			}
		});
	}

	private void postConfigureFailed(final RealSession session,
	                                 final CameraCaptureSession.StateCallback callback,
	                                 Handler target) {
		target.post(new Runnable() {
			public void run() {
				callback.onConfigureFailed(session);
			}
		});
	}

	/* Pick {fourcc, width, height}: MJPEG first (single
	 * queue buffer per frame, decoded by SurfaceTexture),
	 * then YUYV, sized to the texture's default buffer size
	 * when advertised in the stream configurations. */
	private int[] chooseStreamFormat(SurfaceTexture texture) {
		CameraCharacteristics characteristics;
		try {
			characteristics = new CameraManager().getCameraCharacteristics(id);
		} catch (Exception e) {
			return null;
		}
		StreamConfigurationMap configs = characteristics.get(
			CameraCharacteristics.SCALER_AVAILABLE_STREAM_CONFIGURATIONS);
		if (configs == null)
			return null;
		int wantW = texture.getDefaultWidth();
		int wantH = texture.getDefaultHeight();
		int[][] candidates = {
			{ImageFormat.JPEG, FOURCC_MJPEG},
			{ImageFormat.YUV_420_888, FOURCC_YUYV},
		};
		for (int[] candidate : candidates) {
			Size[] sizes = configs.getOutputSizes(candidate[0]);
			if (sizes == null || sizes.length == 0)
				continue;
			Size best = null;
			for (Size size : sizes) {
				if (wantW > 0 && size.getWidth() == wantW && size.getHeight() == wantH) {
					best = size;
					break;
				}
				if (best == null
				        || size.getWidth() * size.getHeight()
				            > best.getWidth() * best.getHeight())
					best = size;
			}
			if (best != null)
				return new int[] {candidate[1], best.getWidth(), best.getHeight()};
		}
		return null;
	}

	private final class RealSession extends CameraCaptureSession {
		private SurfaceTexture texture;
		private int fourcc;
		private int width;
		private int height;
		private boolean configured;
		private volatile boolean streaming;
		private Thread pipelineThread;
		private CaptureRequest repeatingRequest;
		private CaptureCallback repeatingCallback;
		private Handler repeatingHandler;
		private CaptureRequest oneShotRequest;
		private CaptureCallback oneShotCallback;
		private Handler oneShotHandler;
		private int sequenceId;
		private long frameNumber;

		RealSession(SurfaceTexture texture) {
			this.texture = texture;
		}

		void configure(SurfaceTexture texture, int fourcc, int width, int height) {
			this.texture = texture;
			this.fourcc = fourcc;
			this.width = width;
			this.height = height;
			configured = true;
			streaming = true;
			pipelineThread = new Thread(new Runnable() {
				public void run() {
					pipelineLoop();
				}
			}, "oncroc-camera-pipeline-" + id);
			pipelineThread.setDaemon(true);
			pipelineThread.start();
		}

		void stopPipeline() {
			streaming = false;
			Thread thread = pipelineThread;
			if (thread != null) {
				try {
					thread.join(2500);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
			CameraManager.nativeStreamOff(fd);
		}

		private void pipelineLoop() {
			while (streaming) {
				byte[] frame = CameraManager.nativeDequeueFrame(fd);
				if (frame == null)
					continue;
				if (texture != null)
					texture.deliverFrame(fourcc, width, height, frame);
				deliverCaptureCallbacks();
			}
		}

		private void deliverCaptureCallbacks() {
			final long timestamp = SystemClock.elapsedRealtimeNanos();
			final long thisFrame = ++frameNumber;
			final int thisSequence = sequenceId;
			if (repeatingRequest != null && repeatingCallback != null) {
				final CaptureRequest request = repeatingRequest;
				final CaptureCallback callback = repeatingCallback;
				Handler handler = repeatingHandler != null ? repeatingHandler : callbackHandler;
				handler.post(new Runnable() {
					public void run() {
						callback.onCaptureStarted(RealSession.this, request, timestamp, thisFrame);
						callback.onCaptureCompleted(RealSession.this, request,
							new TotalCaptureResult(thisFrame, thisSequence));
					}
				});
			}
			if (oneShotRequest != null && oneShotCallback != null) {
				final CaptureRequest request = oneShotRequest;
				final CaptureCallback callback = oneShotCallback;
				Handler handler = oneShotHandler != null ? oneShotHandler : callbackHandler;
				oneShotRequest = null;
				oneShotCallback = null;
				handler.post(new Runnable() {
					public void run() {
						callback.onCaptureStarted(RealSession.this, request, timestamp, thisFrame);
						callback.onCaptureCompleted(RealSession.this, request,
							new TotalCaptureResult(thisFrame, thisSequence));
					}
				});
			}
		}

		private void requireConfigured() throws CameraAccessException {
			if (!configured)
				throw new CameraAccessException("Capture session not configured",
					CameraAccessException.CAMERA_ERROR);
		}

		@Override
		public int setSingleRepeatingRequest(CaptureRequest request, CaptureCallback listener,
		                                     Handler handler) throws CameraAccessException {
			return setRepeatingRequest(request, listener, handler);
		}

		@Override
		public int setRepeatingRequest(CaptureRequest request, CaptureCallback listener,
		                               Handler handler) throws CameraAccessException {
			requireConfigured();
			repeatingRequest = request;
			repeatingCallback = listener;
			repeatingHandler = handler;
			return ++sequenceId;
		}

		@Override
		public int capture(CaptureRequest request, CaptureCallback listener, Handler handler)
		        throws CameraAccessException {
			requireConfigured();
			oneShotRequest = request;
			oneShotCallback = listener;
			oneShotHandler = handler;
			return ++sequenceId;
		}

		@Override
		public boolean stopRepeating() {
			boolean wasRepeating = repeatingRequest != null;
			repeatingRequest = null;
			repeatingCallback = null;
			repeatingHandler = null;
			return wasRepeating;
		}

		@Override
		public void abortCaptures() {
			stopRepeating();
			oneShotRequest = null;
			oneShotCallback = null;
			oneShotHandler = null;
		}

		@Override
		public void close() {
			stopPipeline();
			synchronized (CameraDevice.this) {
				if (activeSession == this)
					activeSession = null;
			}
		}

		@Override
		public Surface getInputSurface() {
			return null;
		}

		@Override
		public int getCaptureSequenceId() {
			return sequenceId;
		}

		@Override
		public int getRepeatingRequestId() {
			return repeatingRequest != null ? sequenceId : 0;
		}
	}
}
