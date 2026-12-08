package android.hardware.camera2;

import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.os.Handler;
import android.util.Size;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/* Camera enumeration backed by real V4L2 devices: ids are
 * /dev/videoN nodes passing VIDIOC_QUERYCAP, characteristics
 * come from format/frame-size enumeration ioctls, and
 * opening a camera holds a real fd. Capture sessions fail
 * configuration honestly until the preview pipeline lands
 * (see CameraDevice). */
public class CameraManager {

	public static abstract class AvailabilityCallback {
		public abstract void onCameraAvailable(String cameraId);

		public abstract void onCameraUnavailable(String cameraId);

		public void onCameraAccessPrioritiesChanged() {
		}
	}

	// V4L2 fourcc values for the formats we map.
	private static final int V4L2_PIX_FMT_MJPEG = 0x47504A4D;
	private static final int V4L2_PIX_FMT_YUYV = 0x56595559;
	private static final int V4L2_PIX_FMT_UYVY = 0x59565955;
	private static final int V4L2_PIX_FMT_NV12 = 0x3231564E;
	private static final int V4L2_PIX_FMT_NV21 = 0x3132564E;
	private static final int V4L2_PIX_FMT_YUV420 = 0x32315559;

	private final List<AvailabilityCallback> availabilityCallbacks =
		new ArrayList<AvailabilityCallback>();

	public String[] getCameraIdList() {
		return nativeEnumerateCameras();
	}

	private boolean isKnownId(String cameraId) {
		for (String id : nativeEnumerateCameras())
			if (id.equals(cameraId))
				return true;
		return false;
	}

	public CameraCharacteristics getCameraCharacteristics(String cameraId) {
		if (!isKnownId(cameraId))
			throw new IllegalArgumentException("Invalid camera ID: " + cameraId);
		int[] info = nativeCameraInfo(cameraId);
		Map<String, Object> values = new HashMap<String, Object>();
		values.put(CameraCharacteristics.LENS_FACING.getName(),
			CameraCharacteristics.LENS_FACING_EXTERNAL);
		values.put(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL.getName(),
			CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED);
		values.put(CameraCharacteristics.FLASH_INFO_AVAILABLE.getName(), Boolean.FALSE);
		values.put(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM.getName(), 1.0f);
		values.put(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES.getName(),
			new int[] {CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE});

		StreamConfigurationMap configurations = new StreamConfigurationMap();
		int maxWidth = 0;
		int maxHeight = 0;
		if (info != null && info.length >= 3) {
			int formatCount = info[0];
			for (int i = 0; i < formatCount; i++) {
				int fourcc = info[3 + i * 3];
				int width = info[3 + i * 3 + 1];
				int height = info[3 + i * 3 + 2];
				int imageFormat = mapPixelFormat(fourcc);
				if (imageFormat < 0)
					continue;
				configurations.addSizes(imageFormat, new Size[] {new Size(width, height)});
				if (width > maxWidth)
					maxWidth = width;
				if (height > maxHeight)
					maxHeight = height;
			}
		}
		if (maxWidth > 0 && maxHeight > 0) {
			values.put(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE.getName(),
				new Size(maxWidth, maxHeight));
			values.put(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE.getName(),
				new Rect(0, 0, maxWidth, maxHeight));
		}
		values.put(CameraCharacteristics.SCALER_AVAILABLE_STREAM_CONFIGURATIONS.getName(),
			configurations);
		return new CameraCharacteristics(values);
	}

	private int mapPixelFormat(int fourcc) {
		switch (fourcc) {
		case V4L2_PIX_FMT_MJPEG:
			return ImageFormat.JPEG;
		case V4L2_PIX_FMT_YUYV:
		case V4L2_PIX_FMT_UYVY:
		case V4L2_PIX_FMT_NV12:
		case V4L2_PIX_FMT_NV21:
		case V4L2_PIX_FMT_YUV420:
			return ImageFormat.YUV_420_888;
		default:
			return -1;
		}
	}

	public void openCamera(String cameraId, final CameraDevice.StateCallback callback,
	                       Handler handler) throws CameraAccessException {
		if (!isKnownId(cameraId))
			throw new IllegalArgumentException("Invalid camera ID: " + cameraId);
		final Handler target = handler != null ? handler : new Handler();
		int result = nativeOpenCamera(cameraId);
		if (result < 0) {
			int errno = -result;
			if (errno == 16 /* EBUSY */) {
				target.post(new Runnable() {
					public void run() {
						callback.onError(null, CameraAccessException.CAMERA_IN_USE);
					}
				});
			} else if (errno == 24 /* EMFILE */ || errno == 23 /* ENFILE */) {
				target.post(new Runnable() {
					public void run() {
						callback.onError(null, CameraAccessException.MAX_CAMERAS_IN_USE);
					}
				});
			} else {
				target.post(new Runnable() {
					public void run() {
						callback.onError(null, CameraAccessException.CAMERA_ERROR);
					}
				});
			}
			return;
		}
		final CameraDevice device = new CameraDevice(cameraId, result, callback, target);
		for (AvailabilityCallback availability : availabilityCallbacks) {
			final AvailabilityCallback listener = availability;
			target.post(new Runnable() {
				public void run() {
					listener.onCameraUnavailable(cameraId);
				}
			});
		}
		target.post(new Runnable() {
			public void run() {
				callback.onOpened(device);
			}
		});
	}

	public void registerAvailabilityCallback(final AvailabilityCallback callback, Handler handler) {
		if (callback == null)
			return;
		availabilityCallbacks.add(callback);
		final Handler target = handler != null ? handler : new Handler();
		for (String id : nativeEnumerateCameras()) {
			final String cameraId = id;
			target.post(new Runnable() {
				public void run() {
					callback.onCameraAvailable(cameraId);
				}
			});
		}
	}

	public void unregisterAvailabilityCallback(AvailabilityCallback callback) {
		availabilityCallbacks.remove(callback);
	}

	static native String[] nativeEnumerateCameras();

	static native int[] nativeCameraInfo(String cameraId);

	static native int nativeOpenCamera(String cameraId);

	static native void nativeCloseCamera(int fd);

	static native int[] nativeStreamOn(int fd, int fourcc, int width, int height);

	static native byte[] nativeDequeueFrame(int fd);

	static native void nativeStreamOff(int fd);
}
