package android.hardware;

import android.atl.annotation.Export;
import android.os.SystemClock;

public class SensorEvent {

	public final float[] values;

	public Sensor sensor;

	public final long timestamp;

	public int accuracy;

	@Export
	public SensorEvent(float[] values, Sensor sensor) {
		this(values, sensor, SystemClock.elapsedRealtimeNanos());
	}

	public SensorEvent(float[] values, Sensor sensor, long timestamp) {
		this.values = values;
		this.sensor = sensor;
		this.timestamp = timestamp;
	}
}
