package android.hardware;

/** Legacy sensor listener (pre-API 3 style). Registering one
 * is translated to a SensorEventListener internally. */
public interface SensorListener {

	void onSensorChanged(int sensor, float[] values);

	void onAccuracyChanged(int sensor, int accuracy);
}
