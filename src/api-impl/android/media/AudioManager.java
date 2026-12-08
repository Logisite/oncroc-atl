package android.media;

import android.content.Context;
import android.os.Handler;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/* System audio over the host PulseAudio/PipeWire server
 * (libpulse via JNI). Desktop has one master sink volume,
 * so all mapped streams share it; that mapping is
 * documented per-method rather than hidden. When no audio
 * server is reachable, volume reads report 0 and setters
 * log and no-op, which is the truthful serverless state. */
public class AudioManager {

	public static final String PROPERTY_OUTPUT_FRAMES_PER_BUFFER = "android.media.property.OUTPUT_FRAMES_PER_BUFFER";
	public static final String PROPERTY_OUTPUT_SAMPLE_RATE = "android.media.property.OUTPUT_SAMPLE_RATE";

	public static final int STREAM_VOICE_CALL = 0;
	public static final int STREAM_SYSTEM = 1;
	public static final int STREAM_RING = 2;
	public static final int STREAM_MUSIC = 3;
	public static final int STREAM_ALARM = 4;
	public static final int STREAM_NOTIFICATION = 5;
	public static final int STREAM_BLUETOOTH_SCO = 6;
	public static final int STREAM_SYSTEM_ENFORCED = 7;
	public static final int STREAM_DTMF = 8;
	public static final int STREAM_TTS = 9;
	public static final int STREAM_ACCESSIBILITY = 10;
	public static final int STREAM_REMOTE_SUBMIX = 11;

	public static final int USE_DEFAULT_STREAM_TYPE = -2147483648;

	public static final int ADJUST_LOWER = -1;
	public static final int ADJUST_SAME = 0;
	public static final int ADJUST_RAISE = 1;
	public static final int ADJUST_MUTE = -100;
	public static final int ADJUST_UNMUTE = 100;
	public static final int ADJUST_TOGGLE_MUTE = 101;

	public static final int FLAG_SHOW_UI = 1;
	public static final int FLAG_ALLOW_RINGER_MODES = 2;
	public static final int FLAG_PLAY_SOUND = 4;
	public static final int FLAG_REMOVE_SOUND_AND_VIBRATE = 8;

	public static final int RINGER_MODE_SILENT = 0;
	public static final int RINGER_MODE_VIBRATE = 1;
	public static final int RINGER_MODE_NORMAL = 2;

	public static final int MODE_NORMAL = 0;
	public static final int MODE_RINGTONE = 1;
	public static final int MODE_IN_CALL = 2;
	public static final int MODE_IN_COMMUNICATION = 3;

	public static final int GET_DEVICES_INPUTS = 0x0001;
	public static final int GET_DEVICES_OUTPUTS = 0x0002;
	public static final int GET_DEVICES_ALL = GET_DEVICES_OUTPUTS | GET_DEVICES_INPUTS;

	public static final int AUDIOFOCUS_NONE = 0;
	public static final int AUDIOFOCUS_GAIN = 1;
	public static final int AUDIOFOCUS_GAIN_TRANSIENT = 2;
	public static final int AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK = 3;
	public static final int AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE = 4;
	public static final int AUDIOFOCUS_LOSS = -1 * AUDIOFOCUS_GAIN;
	public static final int AUDIOFOCUS_LOSS_TRANSIENT = -1 * AUDIOFOCUS_GAIN_TRANSIENT;
	public static final int AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK = -1 * AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK;

	public static final int AUDIOFOCUS_FLAG_DELAY_OK = 1 << 0;
	public static final int AUDIOFOCUS_FLAG_PAUSES_ON_DUCKABLE_LOSS = 1 << 1;
	public static final int AUDIOFOCUS_FLAG_LOCK = 1 << 2;

	public static final int AUDIOFOCUS_REQUEST_FAILED = 0;
	public static final int AUDIOFOCUS_REQUEST_GRANTED = 1;
	public static final int AUDIOFOCUS_REQUEST_DELAYED = 2;

	public static final int EFFECT_CLICK = 0;
	public static final int EFFECT_DOUBLE_CLICK = 1;
	public static final int EFFECT_TICK = 3;
	public static final int EFFECT_POP = 5;

	private static final int MAX_STREAM_VOLUME = 15;

	private static Boolean backendAvailable;
	private static String cachedSinkName;
	private static String cachedSourceName;
	private static int cachedSampleRate;

	private static final AtomicInteger NEXT_SESSION_ID = new AtomicInteger(1);

	private int ringerMode = RINGER_MODE_NORMAL;
	private int mode = MODE_NORMAL;
	private boolean micMuted;
	private boolean bluetoothScoOn;
	private boolean speakerphoneOn;

	private static class FocusEntry {
		OnAudioFocusChangeListener listener;
		int durationHint;
	}

	private final List<FocusEntry> focusStack = new ArrayList<FocusEntry>();

	public interface OnAudioFocusChangeListener {
		void onAudioFocusChange(int focusChange);
	}

	private static boolean backendAvailable() {
		if (backendAvailable == null) {
			try {
				backendAvailable = nativeAvailable();
			} catch (Exception e) {
				backendAvailable = Boolean.FALSE;
			}
		}
		return backendAvailable;
	}

	private static void refreshServerInfo() {
		if (!backendAvailable())
			return;
		String[] info = nativeGetServerInfo();
		if (info != null && info.length == 3) {
			cachedSinkName = info[0];
			cachedSourceName = info[1];
			try {
				cachedSampleRate = Integer.parseInt(info[2]);
			} catch (Exception ignored) {
			}
		}
	}

	public boolean isBluetoothA2dpOn() {
		// Port-level queries are unavailable through the
		// PipeWire PA emulation (active_port is not populated
		// in sink replies); report not-on rather than guess.
		return false;
	}

	public boolean isBluetoothScoOn() {
		return bluetoothScoOn;
	}

	public void setBluetoothScoOn(boolean on) {
		// No SCO routing control on this backend.
		bluetoothScoOn = on;
	}

	public void stopBluetoothSco() {
		bluetoothScoOn = false;
	}

	public boolean isWiredHeadsetOn() {
		return false;
	}

	public boolean isSpeakerphoneOn() {
		return speakerphoneOn;
	}

	public void setSpeakerphoneOn(boolean on) {
		speakerphoneOn = on;
	}

	public boolean isMicrophoneMute() {
		return micMuted;
	}

	public void setMicrophoneMute(boolean on) {
		micMuted = on;
		if (backendAvailable())
			nativeSetSourceMuted(on);
	}

	public boolean isMusicActive() {
		return backendAvailable() && nativeAnySinkInput();
	}

	public boolean isStreamMute(int streamType) {
		if (!backendAvailable())
			return false;
		int muted = nativeGetSinkMuted();
		return muted == 1;
	}

	public String getProperty(String name) {
		switch (name) {
			case PROPERTY_OUTPUT_FRAMES_PER_BUFFER:
				// 10 ms period at the server sample rate.
				return String.valueOf(Math.max(1, getSampleRate() / 100));
			case PROPERTY_OUTPUT_SAMPLE_RATE:
				return String.valueOf(getSampleRate());
			default:
				System.out.println("AudioManager.getProperty: >" + name + "< not handled");
				return "";
		}
	}

	private int getSampleRate() {
		if (cachedSampleRate == 0)
			refreshServerInfo();
		return cachedSampleRate > 0 ? cachedSampleRate : 48000;
	}

	public int getRingerMode() {
		return ringerMode;
	}

	public void setRingerMode(int ringerMode) {
		this.ringerMode = ringerMode;
	}

	public int getMode() {
		return mode;
	}

	public void setMode(int mode) {
		this.mode = mode;
	}

	public int getStreamVolume(int streamType) {
		if (!backendAvailable())
			return 0;
		int percent = nativeGetSinkVolumePercent();
		if (percent < 0)
			return 0;
		int index = Math.round(percent * MAX_STREAM_VOLUME / 100.0f);
		return Math.max(0, Math.min(MAX_STREAM_VOLUME, index));
	}

	public int getStreamMaxVolume(int streamType) {
		return MAX_STREAM_VOLUME;
	}

	public int getStreamMinVolume(int streamType) {
		return 0;
	}

	public void setStreamVolume(int streamType, int index, int flags) {
		if (!backendAvailable()) {
			System.out.println("AudioManager: no audio server; volume set ignored");
			return;
		}
		int clamped = Math.max(0, Math.min(MAX_STREAM_VOLUME, index));
		int percent = clamped * 100 / MAX_STREAM_VOLUME;
		nativeSetSinkVolumePercent(percent);
		if ((flags & FLAG_PLAY_SOUND) != 0)
			playSoundEffect(EFFECT_CLICK);
	}

	public void adjustStreamVolume(int streamType, int direction, int flags) {
		if (!backendAvailable())
			return;
		switch (direction) {
			case ADJUST_RAISE:
				setStreamVolume(streamType, getStreamVolume(streamType) + 1, flags);
				break;
			case ADJUST_LOWER:
				setStreamVolume(streamType, getStreamVolume(streamType) - 1, flags);
				break;
			case ADJUST_SAME:
				setStreamVolume(streamType, getStreamVolume(streamType), flags);
				break;
			case ADJUST_MUTE:
				nativeSetSinkMuted(true);
				break;
			case ADJUST_UNMUTE:
				nativeSetSinkMuted(false);
				break;
			case ADJUST_TOGGLE_MUTE:
				nativeSetSinkMuted(nativeGetSinkMuted() != 1);
				break;
			default:
				break;
		}
	}

	public void adjustVolume(int direction, int flags) {
		adjustStreamVolume(STREAM_MUSIC, direction, flags);
	}

	public void adjustSuggestedStreamVolume(int direction, int suggestedStreamType, int flags) {
		adjustStreamVolume(suggestedStreamType, direction, flags);
	}

	public void playSoundEffect(int effectType) {
		if (!backendAvailable())
			return;
		final int freq;
		final int durationMs;
		switch (effectType) {
			case EFFECT_TICK:
				freq = 2000;
				durationMs = 30;
				break;
			case EFFECT_POP:
				freq = 600;
				durationMs = 80;
				break;
			case EFFECT_DOUBLE_CLICK:
				freq = 1500;
				durationMs = 50;
				break;
			default:
				freq = 1200;
				durationMs = 60;
				break;
		}
		new Thread(new Runnable() {
			public void run() {
				nativePlayTone(freq, durationMs);
			}
		}, "oncroc-sound-effect").start();
	}

	public void loadSoundEffects() {
	}

	public void unloadSoundEffects() {
	}

	public int generateAudioSessionId() {
		return NEXT_SESSION_ID.getAndIncrement();
	}

	public int requestAudioFocus(OnAudioFocusChangeListener listener, int streamType,
	                             int durationHint) {
		if (listener == null)
			throw new NullPointerException("Illegal null OnAudioFocusChangeListener");
		return pushFocus(listener, durationHint);
	}

	public int requestAudioFocus(AudioFocusRequest focusRequest) {
		if (focusRequest == null)
			throw new NullPointerException("Illegal null AudioFocusRequest");
		OnAudioFocusChangeListener listener = focusRequest.getListenerForAtl();
		if (listener == null)
			return AUDIOFOCUS_REQUEST_GRANTED;
		return pushFocus(listener, focusRequest.getFocusGain());
	}

	public int abandonAudioFocusRequest(AudioFocusRequest focusRequest) {
		if (focusRequest == null)
			throw new NullPointerException("Illegal null AudioFocusRequest");
		OnAudioFocusChangeListener listener = focusRequest.getListenerForAtl();
		if (listener == null)
			return AUDIOFOCUS_REQUEST_FAILED;
		return abandonAudioFocus(listener);
	}

	private int pushFocus(OnAudioFocusChangeListener listener, int durationHint) {
		synchronized (focusStack) {
			// Re-request by same listener replaces its entry.
			for (int i = focusStack.size() - 1; i >= 0; i--)
				if (focusStack.get(i).listener == listener)
					focusStack.remove(i);
			if (!focusStack.isEmpty()) {
				FocusEntry previous = focusStack.get(focusStack.size() - 1);
				int loss;
				switch (durationHint) {
					case AUDIOFOCUS_GAIN:
						loss = AUDIOFOCUS_LOSS;
						break;
					case AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK:
						loss = AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK;
						break;
					default:
						loss = AUDIOFOCUS_LOSS_TRANSIENT;
						break;
				}
				previous.listener.onAudioFocusChange(loss);
			}
			FocusEntry entry = new FocusEntry();
			entry.listener = listener;
			entry.durationHint = durationHint;
			focusStack.add(entry);
		}
		return AUDIOFOCUS_REQUEST_GRANTED;
	}

	public int abandonAudioFocus(OnAudioFocusChangeListener listener) {
		if (listener == null)
			throw new NullPointerException("Illegal null OnAudioFocusChangeListener");
		synchronized (focusStack) {
			for (int i = focusStack.size() - 1; i >= 0; i--) {
				if (focusStack.get(i).listener == listener) {
					boolean wasTop = i == focusStack.size() - 1;
					focusStack.remove(i);
					if (wasTop && !focusStack.isEmpty())
						focusStack.get(focusStack.size() - 1)
							.listener.onAudioFocusChange(AUDIOFOCUS_GAIN);
					break;
				}
			}
		}
		return AUDIOFOCUS_REQUEST_GRANTED;
	}

	public boolean isVolumeFixed() {
		return false;
	}

	public AudioDeviceInfo[] getDevices(int flags) {
		if (!backendAvailable())
			return new AudioDeviceInfo[0];
		refreshServerInfo();
		List<AudioDeviceInfo> devices = new ArrayList<AudioDeviceInfo>();
		int id = 1;
		if ((flags & GET_DEVICES_OUTPUTS) != 0 && cachedSinkName != null) {
			int type = cachedSinkName.contains("bluez")
				? AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
				: cachedSinkName.contains("usb")
					? AudioDeviceInfo.TYPE_USB_DEVICE
					: AudioDeviceInfo.TYPE_BUILTIN_SPEAKER;
			devices.add(new AudioDeviceInfo(type, id++, cachedSinkName));
		}
		if ((flags & GET_DEVICES_INPUTS) != 0 && cachedSourceName != null) {
			int type = cachedSourceName.contains("usb")
				? AudioDeviceInfo.TYPE_USB_HEADSET
				: AudioDeviceInfo.TYPE_BUILTIN_MIC;
			devices.add(new AudioDeviceInfo(type, id++, cachedSourceName));
		}
		return devices.toArray(new AudioDeviceInfo[devices.size()]);
	}

	public interface AudioDeviceCallback {
		void onAudioDevicesAdded(AudioDeviceInfo[] addedDevices);

		void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices);
	}

	public void registerAudioDeviceCallback(AudioDeviceCallback callback, Handler handler) {
		// Port enumeration is unavailable on this backend
		// (active_port is not populated by PipeWire's PA
		// emulation), so callbacks are accepted and simply
		// never fire. Documented in the parity ticket.
	}

	public void unregisterAudioDeviceCallback(AudioDeviceCallback callback) {
	}

	private static native boolean nativeAvailable();

	private static native String[] nativeGetServerInfo();

	private static native int nativeGetSinkVolumePercent();

	private static native int nativeGetSinkMuted();

	private static native void nativeSetSinkVolumePercent(int percent);

	private static native void nativeSetSinkMuted(boolean muted);

	private static native void nativeSetSourceMuted(boolean muted);

	private static native boolean nativeAnySinkInput();

	private static native void nativePlayTone(int freqHz, int durationMs);
}
