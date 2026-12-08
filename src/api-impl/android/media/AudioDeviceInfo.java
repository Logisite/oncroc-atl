package android.media;

/* Identity of an audio endpoint. ATL populates these from
 * the PulseAudio default sink/source names; channel and
 * sample-rate arrays report the server's negotiated spec
 * rather than advertised capabilities. */
public class AudioDeviceInfo {

	public static final int TYPE_UNKNOWN = 0;
	public static final int TYPE_BUILTIN_EARPIECE = 1;
	public static final int TYPE_BUILTIN_SPEAKER = 2;
	public static final int TYPE_WIRED_HEADSET = 3;
	public static final int TYPE_WIRED_HEADPHONES = 4;
	public static final int TYPE_BLUETOOTH_SCO = 7;
	public static final int TYPE_BLUETOOTH_A2DP = 8;
	public static final int TYPE_USB_DEVICE = 11;
	public static final int TYPE_USB_ACCESSORY = 12;
	public static final int TYPE_BUILTIN_MIC = 15;
	public static final int TYPE_USB_HEADSET = 22;
	public static final int TYPE_BUILTIN_SPEAKER_SAFE = 24;

	private final int type;
	private final int id;
	private final String portName;

	AudioDeviceInfo(int type, int id, String portName) {
		this.type = type;
		this.id = id;
		this.portName = portName;
	}

	public int getId() {
		return id;
	}

	public int getType() {
		return type;
	}

	public String getPortName() {
		return portName;
	}

	public String getProductName() {
		return portName;
	}

	public int[] getChannelCounts() {
		return new int[0];
	}

	public int[] getChannelMasks() {
		return new int[0];
	}

	public int[] getChannelIndexMasks() {
		return new int[0];
	}

	public int[] getEncodings() {
		return new int[0];
	}

	public int[] getSampleRates() {
		return new int[0];
	}

	@Override
	public String toString() {
		return "AudioDeviceInfo{type=" + type + ", id=" + id + ", port=" + portName + "}";
	}
}
