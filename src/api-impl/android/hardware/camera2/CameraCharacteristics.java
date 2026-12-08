package android.hardware.camera2;

import android.hardware.camera2.params.StreamConfigurationMap;
import android.util.Size;
import java.util.HashMap;
import java.util.Map;

/* Immutable per-camera capability bag. Keys are the AOSP
 * metadata names; only keys measured from the device are
 * populated (see CameraManager). Absent keys read as null,
 * like AOSP. */
public final class CameraCharacteristics {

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
			Key<?> that = (Key<?>) other;
			return name.equals(that.name);
		}

		@Override
		public int hashCode() {
			return name.hashCode();
		}

		@Override
		public String toString() {
			return name;
		}
	}

	// android.lens
	public static final Key<Integer> LENS_FACING = new Key<Integer>("android.lens.facing", Integer.class);
	public static final int LENS_FACING_FRONT = 0;
	public static final int LENS_FACING_BACK = 1;
	public static final int LENS_FACING_EXTERNAL = 2;

	// android.info
	public static final Key<Integer> INFO_SUPPORTED_HARDWARE_LEVEL =
		new Key<Integer>("android.info.supportedHardwareLevel", Integer.class);
	public static final int INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED = 0;
	public static final int INFO_SUPPORTED_HARDWARE_LEVEL_FULL = 1;
	public static final int INFO_SUPPORTED_HARDWARE_LEVEL_3 = 2;
	public static final int INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY = 254;
	public static final int INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL = 3;

	// android.sensor
	public static final Key<Size> SENSOR_INFO_PIXEL_ARRAY_SIZE =
		new Key<Size>("android.sensor.info.pixelArraySize", Size.class);
	public static final Key<android.graphics.Rect> SENSOR_INFO_ACTIVE_ARRAY_SIZE =
		new Key<android.graphics.Rect>("android.sensor.info.activeArraySize", android.graphics.Rect.class);

	// android.scaler
	public static final Key<StreamConfigurationMap> SCALER_AVAILABLE_STREAM_CONFIGURATIONS =
		new Key<StreamConfigurationMap>("android.scaler.availableStreamConfigurations", StreamConfigurationMap.class);
	public static final Key<Float> SCALER_AVAILABLE_MAX_DIGITAL_ZOOM =
		new Key<Float>("android.scaler.availableMaxDigitalZoom", Float.class);

	// android.flash
	public static final Key<Boolean> FLASH_INFO_AVAILABLE =
		new Key<Boolean>("android.flash.info.available", Boolean.class);

	// android.control
	public static final Key<int[]> CONTROL_AE_AVAILABLE_MODES =
		new Key<int[]>("android.control.aeAvailableModes", int[].class);
	public static final Key<int[]> CONTROL_AF_AVAILABLE_MODES =
		new Key<int[]>("android.control.afAvailableModes", int[].class);

	// android.request
	public static final Key<int[]> REQUEST_AVAILABLE_CAPABILITIES =
		new Key<int[]>("android.request.availableCapabilities", int[].class);
	public static final int REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE = 0;

	private final Map<String, Object> values;

	CameraCharacteristics(Map<String, Object> values) {
		this.values = values;
	}

	public <T> T get(Key<T> key) {
		Object value = values.get(key.getName());
		if (value == null)
			return null;
		return key.getType().cast(value);
	}

	public boolean containsKey(Key<?> key) {
		return values.containsKey(key.getName());
	}

	@Override
	public String toString() {
		return "CameraCharacteristics{keys=" + values.keySet() + "}";
	}
}
