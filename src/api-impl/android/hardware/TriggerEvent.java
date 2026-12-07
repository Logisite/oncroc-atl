package android.hardware;

/** Event delivered by a trigger sensor when it fires. */
public final class TriggerEvent {

	public Sensor sensor;
	public long timestamp;
	public final float[] values;

	TriggerEvent(float[] values) {
		this.values = values;
	}
}
