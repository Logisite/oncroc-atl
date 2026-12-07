package android.hardware;

import android.atl.annotation.Export;

public interface SensorEventListener {

	@Export
	public void onSensorChanged(SensorEvent event);

	/** Default no-op so existing listeners need not implement it. */
	public default void onAccuracyChanged(Sensor sensor, int accuracy) {
	}
}
