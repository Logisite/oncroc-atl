package android.hardware.camera2;

import android.view.Surface;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/* A capture request: template type, target surfaces, and
 * settings values. Storage only until the capture pipeline
 * chunk lands frame delivery. */
public final class CaptureRequest {

	public static final class Key<T> {
		private final String name;
		private final Class<T> type;

		public Key(String name, Class<T> type) {
			this.name = name;
			this.type = type;
		}

		public String getName() {
			return name;
		}

		Class<T> getType() {
			return type;
		}

		@Override
		public boolean equals(Object other) {
			if (this == other)
				return true;
			if (!(other instanceof Key))
				return false;
			return name.equals(((Key<?>) other).name);
		}

		@Override
		public int hashCode() {
			return name.hashCode();
		}
	}

	public static final Key<Integer> CONTROL_MODE = new Key<Integer>("android.control.mode", Integer.class);
	public static final Key<Integer> CONTROL_AE_MODE = new Key<Integer>("android.control.aeMode", Integer.class);
	public static final Key<Integer> CONTROL_AF_MODE = new Key<Integer>("android.control.afMode", Integer.class);
	public static final Key<Integer> FLASH_MODE = new Key<Integer>("android.flash.mode", Integer.class);
	public static final Key<Integer> JPEG_ORIENTATION = new Key<Integer>("android.jpeg.orientation", Integer.class);
	public static final Key<Integer> SENSOR_SENSITIVITY = new Key<Integer>("android.sensor.sensitivity", Integer.class);
	public static final Key<Long> SENSOR_EXPOSURE_TIME = new Key<Long>("android.sensor.exposureTime", Long.class);

	public static final class Builder {
		private final CameraDevice cameraDevice;
		private final int templateType;
		private final List<Surface> targets = new ArrayList<Surface>();
		private final Map<String, Object> settings = new HashMap<String, Object>();

		public Builder(CameraDevice cameraDevice) {
			this.cameraDevice = cameraDevice;
			this.templateType = CameraDevice.TEMPLATE_PREVIEW;
		}

		Builder(CameraDevice cameraDevice, int templateType) {
			this.cameraDevice = cameraDevice;
			this.templateType = templateType;
		}

		public <T> Builder set(CameraCharacteristics.Key<T> key, T value) {
			settings.put(key.getName(), value);
			return this;
		}

		public <T> Builder set(Key<T> key, T value) {
			settings.put(key.getName(), value);
			return this;
		}

		public Builder addTarget(Surface outputSurface) {
			if (outputSurface != null && !targets.contains(outputSurface))
				targets.add(outputSurface);
			return this;
		}

		public Builder removeTarget(Surface outputSurface) {
			targets.remove(outputSurface);
			return this;
		}

		public List<Surface> getTargets() {
			return targets;
		}

		public CameraDevice getCameraDevice() {
			return cameraDevice;
		}

		public CaptureRequest build() {
			return new CaptureRequest(cameraDevice, templateType, targets, settings);
		}
	}

	private final CameraDevice cameraDevice;
	private final int templateType;
	private final List<Surface> surfaces;
	private final Map<String, Object> settings;

	CaptureRequest(CameraDevice cameraDevice, int templateType,
	               List<Surface> surfaces, Map<String, Object> settings) {
		this.cameraDevice = cameraDevice;
		this.templateType = templateType;
		this.surfaces = new ArrayList<Surface>(surfaces);
		this.settings = new HashMap<String, Object>(settings);
	}

	public CameraDevice getCameraDevice() {
		return cameraDevice;
	}

	public List<Surface> getSurfaces() {
		return surfaces;
	}

	@SuppressWarnings("unchecked")
	public <T> T get(Key<T> key) {
		return (T) settings.get(key.getName());
	}
}
