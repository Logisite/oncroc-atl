package android.hardware.camera2;

import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.ImageReader;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Size;
import android.view.Surface;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/* An opened camera device backed by a real V4L2 fd.
 * Sessions stream frames from the device: preview targets
 * (SurfaceTexture surfaces) receive every frame, still
 * targets (ImageReader surfaces) receive frames on capture
 * requests aimed at them. One active session at a time is
 * supported; a second configure attempt fails with
 * onConfigureFailed instead of pretending to multitask. */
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
	private static final int FOURCC_NV12 = 0x3231564E;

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
	                                 CameraCaptureSession.StateCallback callback,
	                                 Handler handler) throws CameraAccessException {
		createSessionInternal(outputs, callback, handler, null);
	}

	public void createCaptureSession(SessionConfiguration config) throws CameraAccessException {
		List<Surface> surfaces = new ArrayList<Surface>();
		for (OutputConfiguration output : config.getOutputConfigurations())
			surfaces.add(output.getSurface());
		createSessionInternal(surfaces, config.getStateCallback(), null, config.getExecutor());
	}

	private void createSessionInternal(List<Surface> outputs,
	                                   final CameraCaptureSession.StateCallback callback,
	                                   Handler handler, Executor executor)
	        throws CameraAccessException {
		synchronized (this) {
			if (closed)
				throw new CameraAccessException(
					"CameraDevice has been closed", CameraAccessException.CAMERA_DISCONNECTED);
		}
		final Handler target = handler != null ? handler : callbackHandler;
		SurfaceTexture texture = null;
		List<ImageReader> readers = new ArrayList<ImageReader>();
		for (Surface surface : outputs) {
			if (surface == null)
				continue;
			if (surface.getTexture() != null && texture == null)
				texture = surface.getTexture();
			if (surface.getImageReader() != null)
				readers.add(surface.getImageReader());
		}
		final RealSession session = new RealSession(texture, readers, executor);
		if ((texture == null && readers.isEmpty()) || activeSession != null) {
			postConfigureFailed(session, callback, target, executor);
			return;
		}
		int[] started = tryStartStreaming(texture, readers);
		if (started == null) {
			postConfigureFailed(session, callback, target, executor);
			return;
		}
		session.configure(started[1], started[2], started[3]);
		synchronized (this) {
			if (closed) {
				session.stopPipeline();
				return;
			}
			activeSession = session;
		}
		postToCallback(target, executor, new Runnable() {
			public void run() {
				callback.onConfigured(session);
			}
		});
	}

	private void postConfigureFailed(final RealSession session,
	                                 final CameraCaptureSession.StateCallback callback,
	                                 Handler target, Executor executor) {
		postToCallback(target, executor, new Runnable() {
			public void run() {
				callback.onConfigureFailed(session);
			}
		});
	}

	private void postToCallback(Handler handler, Executor executor, Runnable runnable) {
		if (executor != null)
			executor.execute(runnable);
		else
			handler.post(runnable);
	}

	/* Try candidate formats in preference order until the
	 * device accepts one. Returns {0, fourcc, width, height}
	 * from the successful start, or null when none worked. */
	private int[] tryStartStreaming(SurfaceTexture texture, List<ImageReader> readers) {
		for (int[] candidate : candidateFormats(texture, readers)) {
			int[] started = CameraManager.nativeStreamOn(
				fd, candidate[0], candidate[1], candidate[2]);
			if (started != null && started[0] == 0)
				return started;
		}
		return null;
	}

	private List<int[]> candidateFormats(SurfaceTexture texture, List<ImageReader> readers) {
		List<int[]> candidates = new ArrayList<int[]>();
		StreamConfigurationMap configs = null;
		try {
			configs = new CameraManager().getCameraCharacteristics(id)
				.get(CameraCharacteristics.SCALER_AVAILABLE_STREAM_CONFIGURATIONS);
		} catch (Exception ignored) {
		}
		// Reader formats drive the choice first: a still
		// capture reader needs its format streamable.
		for (ImageReader reader : readers) {
			if (reader.getImageFormat() == ImageFormat.JPEG) {
				addCandidate(candidates, configs, ImageFormat.JPEG, FOURCC_MJPEG,
					reader.getWidth(), reader.getHeight());
			} else if (reader.getImageFormat() == ImageFormat.YUV_420_888) {
				addCandidate(candidates, configs, ImageFormat.YUV_420_888, FOURCC_YUYV,
					reader.getWidth(), reader.getHeight());
				addCandidate(candidates, configs, ImageFormat.YUV_420_888, FOURCC_NV12,
					reader.getWidth(), reader.getHeight());
			}
		}
		if (texture != null) {
			int wantW = texture.getDefaultWidth();
			int wantH = texture.getDefaultHeight();
			addCandidate(candidates, configs, ImageFormat.JPEG, FOURCC_MJPEG, wantW, wantH);
			addCandidate(candidates, configs, ImageFormat.YUV_420_888, FOURCC_YUYV, wantW, wantH);
			addCandidate(candidates, configs, ImageFormat.YUV_420_888, FOURCC_NV12, wantW, wantH);
		}
		return candidates;
	}

	private void addCandidate(List<int[]> candidates, StreamConfigurationMap configs,
	                          int imageFormat, int fourcc, int wantW, int wantH) {
		Size[] sizes = configs != null ? configs.getOutputSizes(imageFormat) : null;
		if (sizes == null || sizes.length == 0) {
			if (wantW > 0 && wantH > 0)
				candidates.add(new int[] {fourcc, wantW, wantH});
			return;
		}
		Size best = null;
		for (Size size : sizes) {
			if (wantW > 0 && size.getWidth() == wantW && size.getHeight() == wantH) {
				best = size;
				break;
			}
			if (best == null) {
				best = size;
				continue;
			}
			// Prefer the largest size not exceeding the ask,
			// else the overall largest.
			boolean sizeFits = wantW <= 0 || (size.getWidth() <= wantW && size.getHeight() <= wantH);
			boolean bestFits = wantW <= 0 || (best.getWidth() <= wantW && best.getHeight() <= wantH);
			if (sizeFits && !bestFits) {
				best = size;
			} else if (sizeFits == bestFits
			        && size.getWidth() * size.getHeight() > best.getWidth() * best.getHeight()) {
				best = size;
			}
		}
		if (best != null)
			candidates.add(new int[] {fourcc, best.getWidth(), best.getHeight()});
	}

	private final class RealSession extends CameraCaptureSession {
		private SurfaceTexture texture;
		private final List<ImageReader> readers;
		private final Executor callbackExecutor;
		private int fourcc;
		private int width;
		private int height;
		private boolean configured;
		private volatile boolean streaming;
		private Thread pipelineThread;
		private CaptureRequest repeatingRequest;
		private CaptureCallback repeatingCallback;
		private Handler repeatingHandler;
		private List<ImageReader> repeatingReaders = new ArrayList<ImageReader>();
		private CaptureRequest oneShotRequest;
		private CaptureCallback oneShotCallback;
		private Handler oneShotHandler;
		private List<ImageReader> oneShotReaders = new ArrayList<ImageReader>();
		private int sequenceId;
		private long frameNumber;

		RealSession(SurfaceTexture texture, List<ImageReader> readers, Executor executor) {
			this.texture = texture;
			this.readers = readers;
			this.callbackExecutor = executor;
		}

		void configure(int fourcc, int width, int height) {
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
				long timestamp = SystemClock.elapsedRealtimeNanos();
				if (texture != null)
					texture.deliverFrame(fourcc, width, height, frame);
				for (ImageReader reader : repeatingReaders)
					reader.deliverFrame(fourcc, width, height, frame, timestamp);
				boolean oneShotDone = false;
				if (oneShotRequest != null) {
					for (ImageReader reader : oneShotReaders)
						reader.deliverFrame(fourcc, width, height, frame, timestamp);
					oneShotDone = true;
				}
				deliverCaptureCallbacks(timestamp, oneShotDone);
			}
		}

		private void deliverCaptureCallbacks(long timestamp, boolean oneShotConsumed) {
			final long thisFrame = ++frameNumber;
			final int thisSequence = sequenceId;
			if (repeatingRequest != null && repeatingCallback != null) {
				final CaptureRequest request = repeatingRequest;
				final CaptureCallback callback = repeatingCallback;
				postCapture(repeatingHandler, new Runnable() {
					public void run() {
						callback.onCaptureStarted(RealSession.this, request, timestamp, thisFrame);
						callback.onCaptureCompleted(RealSession.this, request,
							new TotalCaptureResult(thisFrame, thisSequence));
					}
				});
			}
			if (oneShotConsumed && oneShotRequest != null && oneShotCallback != null) {
				final CaptureRequest request = oneShotRequest;
				final CaptureCallback callback = oneShotCallback;
				final Handler handler = oneShotHandler;
				oneShotRequest = null;
				oneShotCallback = null;
				oneShotReaders = new ArrayList<ImageReader>();
				postCapture(handler, new Runnable() {
					public void run() {
						callback.onCaptureStarted(RealSession.this, request, timestamp, thisFrame);
						callback.onCaptureCompleted(RealSession.this, request,
							new TotalCaptureResult(thisFrame, thisSequence));
					}
				});
			}
		}

		private void postCapture(Handler handler, Runnable runnable) {
			if (callbackExecutor != null)
				callbackExecutor.execute(runnable);
			else if (handler != null)
				handler.post(runnable);
			else
				callbackHandler.post(runnable);
		}

		private List<ImageReader> readersOf(CaptureRequest request) {
			List<ImageReader> result = new ArrayList<ImageReader>();
			for (Surface surface : request.getSurfaces()) {
				if (surface != null && surface.getImageReader() != null
				        && !result.contains(surface.getImageReader()))
					result.add(surface.getImageReader());
			}
			return result;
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
			repeatingReaders = readersOf(request);
			return ++sequenceId;
		}

		@Override
		public int capture(CaptureRequest request, CaptureCallback listener, Handler handler)
		        throws CameraAccessException {
			requireConfigured();
			oneShotRequest = request;
			oneShotCallback = listener;
			oneShotHandler = handler;
			oneShotReaders = readersOf(request);
			if (oneShotReaders.isEmpty() && texture == null) {
				// No surface can receive this capture.
				oneShotRequest = null;
				oneShotCallback = null;
				oneShotHandler = null;
				throw new CameraAccessException("Capture request has no output surface",
					CameraAccessException.CAMERA_ERROR);
			}
			return ++sequenceId;
		}

		@Override
		public boolean stopRepeating() {
			boolean wasRepeating = repeatingRequest != null;
			repeatingRequest = null;
			repeatingCallback = null;
			repeatingHandler = null;
			repeatingReaders = new ArrayList<ImageReader>();
			return wasRepeating;
		}

		@Override
		public void abortCaptures() {
			stopRepeating();
			oneShotRequest = null;
			oneShotCallback = null;
			oneShotHandler = null;
			oneShotReaders = new ArrayList<ImageReader>();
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
