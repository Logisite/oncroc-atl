package android.hardware.camera2;

import android.util.AndroidException;

public class CameraAccessException extends AndroidException {

	public static final int CAMERA_DISABLED = 1;
	public static final int CAMERA_DISCONNECTED = 2;
	public static final int CAMERA_ERROR = 3;
	public static final int CAMERA_IN_USE = 4;
	public static final int MAX_CAMERAS_IN_USE = 5;

	private final int reason;

	public CameraAccessException(String cameraId) {
		super(cameraId);
		reason = CAMERA_ERROR;
	}

	public CameraAccessException(int reason) {
		super("CameraAccessException (reason " + reason + ")");
		this.reason = reason;
	}

	public CameraAccessException(String message, int reason) {
		super(message);
		this.reason = reason;
	}

	public CameraAccessException(String message, Throwable cause) {
		super(message, cause);
		reason = CAMERA_ERROR;
	}

	public CameraAccessException(String message, int reason, Throwable cause) {
		super(message, cause);
		this.reason = reason;
	}

	public int getReason() {
		return reason;
	}
}
