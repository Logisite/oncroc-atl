package android.hardware;

import java.nio.channels.Channel;

/* Direct sensor-to-memory channel. No direct channels are
 * created in ATL (createDirectChannel returns null), so
 * this type exists for signature compatibility only. */
public final class SensorDirectChannel implements Channel {

	public static final int RATE_STOP = 0;
	public static final int RATE_NORMAL = 1;
	public static final int RATE_FAST = 2;
	public static final int RATE_VERY_FAST = 3;

	public static final int TYPE_MEMORY_FILE = 1;
	public static final int TYPE_HARDWARE_BUFFER = 2;

	SensorDirectChannel() {
	}

	public void close() {
	}

	public int configure(Sensor sensor, int rate) {
		return -1;
	}

	@Override
	protected void finalize() throws Throwable {
		super.finalize();
	}

	public boolean isOpen() {
		return false;
	}
}
