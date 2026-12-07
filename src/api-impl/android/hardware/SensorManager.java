package android.hardware;

import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Handler;
import android.os.MemoryFile;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/* Sensor capability and math for ATL's two wired sensors:
 * accelerometer (native hook) and orientation (derived
 * from location bearing, azimuth only). Everything else
 * reports absent truthfully: getDefaultSensor returns null,
 * registerListener returns false, trigger/direct/dynamic
 * channels are unsupported. Previously registration
 * returned true for anything and getDefaultSensor
 * fabricated sensors that never fired. */
public class SensorManager {

	public static final float STANDARD_GRAVITY = 9.80665f;
	public static final float GRAVITY_EARTH = 9.80665f;
	public static final float GRAVITY_MOON = 1.6f;
	public static final float GRAVITY_MERCURY = 3.7f;
	public static final float GRAVITY_VENUS = 8.87f;
	public static final float GRAVITY_MARS = 3.71f;
	public static final float GRAVITY_JUPITER = 23.12f;
	public static final float GRAVITY_SATURN = 8.96f;
	public static final float GRAVITY_URANUS = 8.69f;
	public static final float GRAVITY_NEPTUNE = 11.0f;
	public static final float GRAVITY_PLUTO = 0.6f;
	public static final float GRAVITY_SUN = 275.0f;
	public static final float GRAVITY_DEATH_STAR_I = 3.5303614E-7f;
	public static final float GRAVITY_THE_ISLAND = 4.815162f;

	public static final float MAGNETIC_FIELD_EARTH_MAX = 60.0f;
	public static final float MAGNETIC_FIELD_EARTH_MIN = 30.0f;
	public static final float PRESSURE_STANDARD_ATMOSPHERE = 1013.25f;

	public static final float LIGHT_SUNLIGHT = 110000.0f;
	public static final float LIGHT_SUNLIGHT_MAX = 120000.0f;
	public static final float LIGHT_SHADE = 20000.0f;
	public static final float LIGHT_OVERCAST = 10000.0f;
	public static final float LIGHT_SUNRISE = 400.0f;
	public static final float LIGHT_CLOUDY = 100.0f;
	public static final float LIGHT_FULLMOON = 0.25f;
	public static final float LIGHT_NO_MOON = 0.001f;

	public static final int DATA_X = 0;
	public static final int DATA_Y = 1;
	public static final int DATA_Z = 2;
	public static final int RAW_DATA_X = 3;
	public static final int RAW_DATA_Y = 4;
	public static final int RAW_DATA_Z = 5;
	public static final int RAW_DATA_INDEX = 3;

	public static final int AXIS_X = 1;
	public static final int AXIS_Y = 2;
	public static final int AXIS_Z = 3;
	public static final int AXIS_MINUS_X = 129;
	public static final int AXIS_MINUS_Y = 130;
	public static final int AXIS_MINUS_Z = 131;

	public static final int SENSOR_MIN = 1;
	public static final int SENSOR_MAX = 64;
	public static final int SENSOR_ALL = 127;
	public static final int SENSOR_TRICORDER = 64;
	public static final int SENSOR_ACCELEROMETER = 2;
	public static final int SENSOR_MAGNETIC_FIELD = 8;
	public static final int SENSOR_ORIENTATION = 1;
	public static final int SENSOR_ORIENTATION_RAW = 128;
	public static final int SENSOR_LIGHT = 16;
	public static final int SENSOR_TEMPERATURE = 4;
	public static final int SENSOR_PROXIMITY = 32;

	public static final int SENSOR_DELAY_FASTEST = 0;
	public static final int SENSOR_DELAY_GAME = 1;
	public static final int SENSOR_DELAY_UI = 2;
	public static final int SENSOR_DELAY_NORMAL = 3;

	public static final int SENSOR_STATUS_UNRELIABLE = 0;
	public static final int SENSOR_STATUS_ACCURACY_LOW = 1;
	public static final int SENSOR_STATUS_ACCURACY_MEDIUM = 2;
	public static final int SENSOR_STATUS_ACCURACY_HIGH = 3;
	public static final int SENSOR_STATUS_NO_CONTACT = -1;

	/** Callback for hot-plugged dynamic sensors. */
	public static abstract class DynamicSensorCallback {
		public void onDynamicSensorConnected(Sensor dynamicSensor) {
		}

		public void onDynamicSensorDisconnected(Sensor dynamicSensor) {
		}
	}

	private static class Registration {
		final SensorEventListener listener;
		final Sensor sensor;
		final Handler handler;
		boolean active = true;
		Object legacyTag;
		LocationManager locationManager;
		LocationListener locationListener;

		Registration(SensorEventListener listener, Sensor sensor, Handler handler) {
			this.listener = listener;
			this.sensor = sensor;
			this.handler = handler;
		}

		void deliver(final SensorEvent event) {
			if (!active)
				return;
			if (handler == null) {
				listener.onSensorChanged(event);
			} else {
				handler.post(new Runnable() {
					public void run() {
						if (active)
							listener.onSensorChanged(event);
					}
				});
			}
		}
	}

	private static final List<Registration> REGISTRATIONS =
		Collections.synchronizedList(new ArrayList<Registration>());
	private static final List<DynamicSensorCallback> DYNAMIC_CALLBACKS =
		Collections.synchronizedList(new ArrayList<DynamicSensorCallback>());

	private static boolean isSupportedType(int type) {
		return type == Sensor.TYPE_ACCELEROMETER || type == Sensor.TYPE_ORIENTATION;
	}

	public Sensor getDefaultSensor(int type) {
		return getDefaultSensor(type, false);
	}

	public Sensor getDefaultSensor(int type, boolean wakeUp) {
		// wakeUp is not modelled: neither wired sensor is a
		// wake-up sensor in ATL.
		return isSupportedType(type) ? new Sensor(type) : null;
	}

	public List<Sensor> getSensorList(int type) {
		List<Sensor> result = new ArrayList<Sensor>();
		if (type == Sensor.TYPE_ALL) {
			result.add(new Sensor(Sensor.TYPE_ACCELEROMETER));
			result.add(new Sensor(Sensor.TYPE_ORIENTATION));
		} else if (isSupportedType(type)) {
			result.add(new Sensor(type));
		}
		return result;
	}

	public int getSensors() {
		return getSensorList(Sensor.TYPE_ALL).size();
	}

	public List<Sensor> getDynamicSensorList(int type) {
		return new ArrayList<Sensor>();
	}

	public boolean isDynamicSensorDiscoverySupported() {
		return false;
	}

	public void registerDynamicSensorCallback(DynamicSensorCallback callback) {
		registerDynamicSensorCallback(callback, null);
	}

	public void registerDynamicSensorCallback(DynamicSensorCallback callback, Handler handler) {
		if (callback != null && !DYNAMIC_CALLBACKS.contains(callback))
			DYNAMIC_CALLBACKS.add(callback);
	}

	public void unregisterDynamicSensorCallback(DynamicSensorCallback callback) {
		DYNAMIC_CALLBACKS.remove(callback);
	}

	public SensorDirectChannel createDirectChannel(MemoryFile memoryFile) {
		return null;
	}

	public SensorDirectChannel createDirectChannel(android.hardware.HardwareBuffer hardwareBuffer) {
		return null;
	}

	public boolean registerListener(SensorEventListener listener, Sensor sensor,
	                                int samplingPeriodUs) {
		return registerListener(listener, sensor, samplingPeriodUs, 0, null);
	}

	public boolean registerListener(final SensorEventListener listener, Sensor sensor,
	                                int samplingPeriodUs, Handler handler) {
		return registerListener(listener, sensor, samplingPeriodUs, 0, handler);
	}

	public boolean registerListener(SensorEventListener listener, Sensor sensor,
	                                int samplingPeriodUs, int maxBatchReportLatencyUs) {
		return registerListener(listener, sensor, samplingPeriodUs, maxBatchReportLatencyUs, null);
	}

	public boolean registerListener(final SensorEventListener listener, final Sensor sensor,
	                                int samplingPeriodUs, int maxBatchReportLatencyUs,
	                                final Handler handler) {
		if (listener == null || sensor == null || !isSupportedType(sensor.getType()))
			return false;

		unregisterListener(listener, sensor);
		final Registration registration = new Registration(listener, sensor, handler);

		SensorEventListener forwarding = new SensorEventListener() {
			public void onSensorChanged(SensorEvent event) {
				registration.deliver(event);
			}

			public void onAccuracyChanged(Sensor accuracySensor, int accuracy) {
				if (registration.active)
					listener.onAccuracyChanged(accuracySensor, accuracy);
			}
		};

		if (sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
			register_accelerometer_listener_native(forwarding, sensor, samplingPeriodUs);
		} else if (sensor.getType() == Sensor.TYPE_ORIENTATION) {
			registration.locationManager = new LocationManager();
			registration.locationListener = new LocationListener() {
				public void onLocationChanged(Location location) {
					float[] values = new float[] {
						location.getBearing(), 0.0f, 0.0f};
					registration.deliver(new SensorEvent(values, sensor));
				}
			};
			registration.locationManager.requestLocationUpdates(
				null, 0, 0, registration.locationListener);
		}
		REGISTRATIONS.add(registration);
		return true;
	}

	public boolean registerListener(final SensorListener listener, int sensorType) {
		return registerListener(listener, sensorType, SENSOR_DELAY_NORMAL);
	}

	public boolean registerListener(final SensorListener listener, final int sensorType,
	                                int samplingPeriodUs) {
		if (listener == null)
			return false;
		Sensor sensor = getDefaultSensor(sensorType);
		if (sensor == null)
			return false;
		SensorEventListener adapter = new SensorEventListener() {
			public void onSensorChanged(SensorEvent event) {
				listener.onSensorChanged(sensorType, event.values);
			}

			public void onAccuracyChanged(Sensor accuracySensor, int accuracy) {
				listener.onAccuracyChanged(sensorType, accuracy);
			}
		};
		boolean registered = registerListener(adapter, sensor, samplingPeriodUs);
		if (registered) {
			synchronized (REGISTRATIONS) {
				for (Registration registration : REGISTRATIONS)
					if (registration.listener == adapter)
						registration.legacyTag = listener;
			}
		}
		return registered;
	}

	public void unregisterListener(SensorEventListener listener) {
		unregisterListener(listener, null);
	}

	public void unregisterListener(SensorEventListener listener, Sensor sensor) {
		if (listener == null)
			return;
		synchronized (REGISTRATIONS) {
			for (int i = REGISTRATIONS.size() - 1; i >= 0; i--) {
				Registration registration = REGISTRATIONS.get(i);
				if (registration.listener == listener
				        && (sensor == null || registration.sensor == sensor)) {
					registration.active = false;
					if (registration.locationManager != null
					        && registration.locationListener != null)
						registration.locationManager.removeUpdates(registration.locationListener);
					REGISTRATIONS.remove(i);
				}
			}
		}
	}

	public void unregisterListener(SensorListener listener) {
		unregisterLegacy(listener, -1);
	}

	public void unregisterListener(SensorListener listener, int sensorType) {
		unregisterLegacy(listener, sensorType);
	}

	private void unregisterLegacy(SensorListener listener, int sensorType) {
		if (listener == null)
			return;
		synchronized (REGISTRATIONS) {
			for (int i = REGISTRATIONS.size() - 1; i >= 0; i--) {
				Registration registration = REGISTRATIONS.get(i);
				if (registration.legacyTag == listener
				        && (sensorType < 0 || registration.sensor.getType() == sensorType)) {
					registration.active = false;
					if (registration.locationManager != null
					        && registration.locationListener != null)
						registration.locationManager.removeUpdates(registration.locationListener);
					REGISTRATIONS.remove(i);
				}
			}
		}
	}

	public boolean flush(SensorEventListener listener) {
		// No FIFO batching on the wired sensors.
		return false;
	}

	public boolean requestTriggerSensor(TriggerEventListener listener, Sensor sensor) {
		return false;
	}

	public boolean cancelTriggerSensor(TriggerEventListener listener, Sensor sensor) {
		return false;
	}

	native void register_accelerometer_listener_native(SensorEventListener listener,
	                                                   Sensor sensor, int sampling_period);

	/* ---- Static math (AOSP algorithms) ------------------- */

	public static boolean getRotationMatrix(float[] R, float[] I,
	                                        float[] gravity, float[] geomagnetic) {
		float ax = gravity[0], ay = gravity[1], az = gravity[2];
		float normA = (float) Math.sqrt(ax * ax + ay * ay + az * az);
		if (normA < 0.0001f)
			return false;
		float invA = 1.0f / normA;
		ax *= invA;
		ay *= invA;
		az *= invA;

		float ex = geomagnetic[0], ey = geomagnetic[1], ez = geomagnetic[2];
		float hx = ey * az - ez * ay;
		float hy = ez * ax - ex * az;
		float hz = ex * ay - ey * ax;
		float normH = (float) Math.sqrt(hx * hx + hy * hy + hz * hz);
		if (normH < 0.1f)
			return false;
		float invH = 1.0f / normH;
		hx *= invH;
		hy *= invH;
		hz *= invH;

		float mx = ay * hz - az * hy;
		float my = az * hx - ax * hz;
		float mz = ax * hy - ay * hx;

		if (R != null) {
			if (R.length == 16) {
				R[0] = hx; R[1] = hy; R[2] = hz;
				R[4] = mx; R[5] = my; R[6] = mz;
				R[8] = ax; R[9] = ay; R[10] = az;
				R[3] = R[7] = R[11] = R[12] = R[13] = R[14] = 0;
				R[15] = 1;
			} else {
				R[0] = hx; R[1] = hy; R[2] = hz;
				R[3] = mx; R[4] = my; R[5] = mz;
				R[6] = ax; R[7] = ay; R[8] = az;
			}
		}
		if (I != null && I.length >= 5) {
			float invE = 1.0f / (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
			float c = (mx * ex + my * ey + mz * ez) * invE;
			float s = (ax * ex + ay * ey + az * ez) * invE;
			I[0] = c;
			I[1] = s;
			I[2] = 0;
			I[3] = 0;
			I[4] = 1;
		}
		return true;
	}

	public static void getRotationMatrixFromVector(float[] R, float[] rotationVector) {
		float x = rotationVector[0], y = rotationVector[1], z = rotationVector[2];
		float q0;
		if (rotationVector.length >= 4) {
			q0 = rotationVector[3];
		} else {
			float s = 1 - x * x - y * y - z * z;
			q0 = s > 0 ? (float) Math.sqrt(s) : 0;
		}
		float q1 = x, q2 = y, q3 = z;
		float xx = q1 * q1, yy = q2 * q2, zz = q3 * q3;
		float xy = q1 * q2, yz = q2 * q3, xz = q1 * q3;
		float wx = q0 * q1, wy = q0 * q2, wz = q0 * q3;

		if (R.length == 16) {
			R[0] = 1 - 2 * (yy + zz); R[1] = 2 * (xy - wz);     R[2] = 2 * (xz + wy);
			R[4] = 2 * (xy + wz);     R[5] = 1 - 2 * (xx + zz); R[6] = 2 * (yz - wx);
			R[8] = 2 * (xz - wy);     R[9] = 2 * (yz + wx);     R[10] = 1 - 2 * (xx + yy);
			R[3] = R[7] = R[11] = R[12] = R[13] = R[14] = 0;
			R[15] = 1;
		} else {
			R[0] = 1 - 2 * (yy + zz); R[1] = 2 * (xy - wz);     R[2] = 2 * (xz + wy);
			R[3] = 2 * (xy + wz);     R[4] = 1 - 2 * (xx + zz); R[5] = 2 * (yz - wx);
			R[6] = 2 * (xz - wy);     R[7] = 2 * (yz + wx);     R[8] = 1 - 2 * (xx + yy);
		}
	}

	public static void getQuaternionFromVector(float[] quaternion, float[] rotationVector) {
		float x = rotationVector[0], y = rotationVector[1], z = rotationVector[2];
		float q0;
		if (rotationVector.length >= 4) {
			q0 = rotationVector[3];
		} else {
			float s = 1 - x * x - y * y - z * z;
			q0 = s > 0 ? (float) Math.sqrt(s) : 0;
		}
		quaternion[0] = q0;
		quaternion[1] = x;
		quaternion[2] = y;
		quaternion[3] = z;
	}

	public static float[] getOrientation(float[] R, float[] values) {
		if (values == null)
			values = new float[3];
		if (R.length == 16) {
			values[0] = (float) Math.atan2(R[1], R[5]);
			values[1] = (float) Math.asin(-R[9]);
			values[2] = (float) Math.atan2(-R[8], R[10]);
		} else {
			values[0] = (float) Math.atan2(R[1], R[4]);
			values[1] = (float) Math.asin(-R[7]);
			values[2] = (float) Math.atan2(-R[6], R[8]);
		}
		return values;
	}

	public static float getInclination(float[] I) {
		return (float) Math.atan2(I[1], I[0]);
	}

	/* Standard-atmosphere altitude difference between two
	 * pressures in hPa; AOSP's gravity-table flavour of this
	 * computation is not reproduced bit-for-bit. */
	public static float getAltitude(float p0, float p1) {
		if (p0 <= 0 || p1 <= 0)
			return 0f;
		return (float) (44330.77 * (1 - Math.pow(p1 / p0, 1.0 / 5.255)));
	}

	public static void getAngleChange(float[] angleChange, float[] R, float[] prevR) {
		float[] cur = to3x3(R);
		float[] prev = to3x3(prevR);
		float[] diff = new float[9];
		for (int i = 0; i < 3; i++)
			for (int j = 0; j < 3; j++) {
				float sum = 0;
				for (int k = 0; k < 3; k++)
					sum += cur[i * 3 + k] * prev[j * 3 + k];
				diff[i * 3 + j] = sum;
			}
		angleChange[0] = (float) Math.atan2(diff[1], diff[4]);
		angleChange[1] = (float) Math.asin(-diff[7]);
		angleChange[2] = (float) Math.atan2(-diff[6], diff[8]);
	}

	private static float[] to3x3(float[] R) {
		if (R.length == 9)
			return R;
		return new float[] {
			R[0], R[1], R[2], R[4], R[5], R[6], R[8], R[9], R[10]};
	}

	public static boolean remapCoordinateSystem(float[] inR, int X, int Y, float[] outR) {
		float[] xAxis = axisVector(X);
		float[] yAxis = axisVector(Y);
		if (xAxis == null || yAxis == null)
			return false;
		float[] zAxis = new float[] {
			xAxis[1] * yAxis[2] - xAxis[2] * yAxis[1],
			xAxis[2] * yAxis[0] - xAxis[0] * yAxis[2],
			xAxis[0] * yAxis[1] - xAxis[1] * yAxis[0]};
		float[][] basis = {xAxis, yAxis, zAxis};
		if (inR.length == 16) {
			float[] copy16 = inR.clone();
			for (int row = 0; row < 3; row++) {
				float[] source = basis[row];
				outR[row * 4] = source[0] * copy16[0] + source[1] * copy16[4] + source[2] * copy16[8];
				outR[row * 4 + 1] = source[0] * copy16[1] + source[1] * copy16[5] + source[2] * copy16[9];
				outR[row * 4 + 2] = source[0] * copy16[2] + source[1] * copy16[6] + source[2] * copy16[10];
				outR[row * 4 + 3] = 0;
			}
			outR[12] = outR[13] = outR[14] = 0;
			outR[15] = 1;
		} else {
			float[] copy = inR == outR ? inR.clone() : inR;
			for (int row = 0; row < 3; row++) {
				float[] source = basis[row];
				outR[row * 3] = source[0] * copy[0] + source[1] * copy[3] + source[2] * copy[6];
				outR[row * 3 + 1] = source[0] * copy[1] + source[1] * copy[4] + source[2] * copy[7];
				outR[row * 3 + 2] = source[0] * copy[2] + source[1] * copy[5] + source[2] * copy[8];
			}
		}
		return true;
	}

	private static float[] axisVector(int axis) {
		switch (axis) {
		case AXIS_X: return new float[] {1, 0, 0};
		case AXIS_Y: return new float[] {0, 1, 0};
		case AXIS_Z: return new float[] {0, 0, 1};
		case AXIS_MINUS_X: return new float[] {-1, 0, 0};
		case AXIS_MINUS_Y: return new float[] {0, -1, 0};
		case AXIS_MINUS_Z: return new float[] {0, 0, -1};
		default: return null;
		}
	}
}
