package android.media;

import android.atl.annotation.Export;
import android.os.Handler;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/* PCM output over the host ALSA default device (which on
 * this desktop stack is the PipeWire ALSA plugin, so tracks
 * mix through the same server as everything else). Stream
 * mode queues samples as written; static mode buffers them
 * Java-side and writes them out on play(), which is how
 * AOSP exposes MODE_STATIC. Encodings served by the native
 * layer are PCM 16-bit, PCM 8-bit and PCM float; anything
 * else leaves the track uninitialized and writes fail with
 * ERROR_INVALID_OPERATION, mirroring unsupported-format
 * handling on real hardware. */
public class AudioTrack {

	public interface OnPlaybackPositionUpdateListener {
		void onMarkerReached(AudioTrack track);

		@Export
		void onPeriodicNotification(AudioTrack track);
	}

	public static final int SUCCESS = 0;
	public static final int ERROR = -1;
	public static final int ERROR_BAD_VALUE = -2;
	public static final int ERROR_INVALID_OPERATION = -3;
	public static final int ERROR_DEAD_OBJECT = -6;

	public static final int PLAYSTATE_STOPPED = 1;
	public static final int PLAYSTATE_PAUSED = 2;
	public static final int PLAYSTATE_PLAYING = 3;

	public static final int STATE_UNINITIALIZED = 0;
	public static final int STATE_INITIALIZED = 1;
	public static final int STATE_NO_STATIC_DATA = 2;

	public static final int MODE_STATIC = 0;
	public static final int MODE_STREAM = 1;

	public static final int WRITE_BLOCKING = 0;
	public static final int WRITE_NON_BLOCKING = 1;

	public static final int PERFORMANCE_MODE_NONE = 0;
	public static final int PERFORMANCE_MODE_LOW_LATENCY = 1;
	public static final int PERFORMANCE_MODE_POWER_SAVING = 2;

	public static final int DUAL_MONO_MODE_OFF = 0;
	public static final int DUAL_MONO_MODE_LR = 1;
	public static final int DUAL_MONO_MODE_LL = 2;
	public static final int DUAL_MONO_MODE_RR = 3;

	public static final int ENCAPSULATION_MODE_NONE = 0;
	public static final int ENCAPSULATION_MODE_ELEMENTARY_STREAM = 1;

	public static final int ENCAPSULATION_METADATA_TYPE_FRAMEWORK_TUNER = 1;
	public static final int ENCAPSULATION_METADATA_TYPE_DVB_AD_DESCRIPTOR = 2;
	public static final int ENCAPSULATION_METADATA_TYPE_SUPPLEMENTARY_AUDIO_PLACEMENT = 3;

	public static final int SUPPLEMENTARY_AUDIO_PLACEMENT_NORMAL = 0;
	public static final int SUPPLEMENTARY_AUDIO_PLACEMENT_LEFT = 1;
	public static final int SUPPLEMENTARY_AUDIO_PLACEMENT_RIGHT = 2;

	private static final AtomicInteger NEXT_SESSION_ID = new AtomicInteger(1);

	int streamType;
	int sampleRateInHz;
	int channelConfig;
	int audioFormat;
	int bufferSizeInBytes;
	int mode;
	private final AudioAttributes audioAttributes;
	private int sessionId;
	private int performanceMode;
	private int state = STATE_UNINITIALIZED;
	private int playbackState = PLAYSTATE_STOPPED;
	private float volume = 1.f;
	private boolean released;

	private long writtenFrames;
	private long headOffsetFrames;
	private int notificationPeriodInFrames;
	private long nextPeriodicThreshold;
	private int notificationMarkerInFrames;
	private boolean markerFired;
	private int startThresholdInFrames;
	private int underrunCount;
	private byte[] staticData;

	// for native code's use
	long pcm_handle;
	long params;
	long callback_data;
	int channels;
	int period_time;
	boolean periodCallbackRegistered;
	volatile OnPlaybackPositionUpdateListener periodic_update_listener;
	volatile Handler listener_handler;

	public AudioTrack(int streamType, int sampleRateInHz, int channelConfig, int audioFormat, int bufferSizeInBytes, int mode) {
		this(makeLegacyAttributes(streamType), streamType, sampleRateInHz, channelConfig,
			audioFormat, bufferSizeInBytes, mode, 0, PERFORMANCE_MODE_NONE);
	}

	public AudioTrack(int streamType, int sampleRateInHz, int channelConfig, int audioFormat, int bufferSizeInBytes, int mode, int sessionId) {
		this(makeLegacyAttributes(streamType), streamType, sampleRateInHz, channelConfig,
			audioFormat, bufferSizeInBytes, mode, sessionId, PERFORMANCE_MODE_NONE);
	}

	public AudioTrack(AudioAttributes attributes, AudioFormat format, int bufferSizeInBytes, int mode, int sessionId) {
		this(attributes, format, bufferSizeInBytes, mode, sessionId, PERFORMANCE_MODE_NONE);
	}

	AudioTrack(AudioAttributes attributes, AudioFormat format, int bufferSizeInBytes, int mode, int sessionId, int performanceMode) {
		this(requireAttributes(attributes), requireFormatStreamType(attributes, format),
			format.sampleRate, format.channelMask, format.encoding,
			bufferSizeInBytes, mode, sessionId, performanceMode);
	}

	private AudioTrack(AudioAttributes attributes, int streamType, int sampleRateInHz, int channelConfig, int audioFormat, int bufferSizeInBytes, int mode, int sessionId, int performanceMode) {
		this.audioAttributes = attributes;
		this.streamType = streamType;
		this.sampleRateInHz = sampleRateInHz;
		this.channelConfig = channelConfig;
		this.audioFormat = audioFormat;
		this.bufferSizeInBytes = bufferSizeInBytes;
		this.mode = mode;
		this.performanceMode = performanceMode;
		this.sessionId = sessionId > 0 ? sessionId : NEXT_SESSION_ID.getAndIncrement();
		this.channels = Integer.bitCount(channelConfig);

		if (!isSupportedFormat()) {
			System.out.println("AudioTrack: unsupported parameters (rate=" + sampleRateInHz
				+ ", mask=" + channelConfig + ", encoding=" + audioFormat
				+ ", buffer=" + bufferSizeInBytes + ", mode=" + mode + ")");
			return;
		}
		if (!native_constructor(streamType, sampleRateInHz, channelConfig, audioFormat,
				bufferSizeInBytes, mode, performanceMode)) {
			System.out.println("AudioTrack: native device setup failed");
			return;
		}
		state = mode == MODE_STATIC ? STATE_NO_STATIC_DATA : STATE_INITIALIZED;
	}

	private static AudioAttributes makeLegacyAttributes(int streamType) {
		AudioAttributes attributes = new AudioAttributes();
		attributes.streamType = streamType;
		return attributes;
	}

	private static AudioAttributes requireAttributes(AudioAttributes attributes) {
		if (attributes == null)
			throw new IllegalArgumentException("AudioAttributes must not be null");
		return attributes;
	}

	private static int requireFormatStreamType(AudioAttributes attributes, AudioFormat format) {
		if (format == null)
			throw new IllegalArgumentException("AudioFormat must not be null");
		return attributes.streamType;
	}

	private boolean isSupportedFormat() {
		return sampleRateInHz >= 4000 && sampleRateInHz <= 768000
			&& channels >= 1 && channels <= 8
			&& isSupportedEncoding(audioFormat)
			&& bufferSizeInBytes >= frameSizeBytes()
			&& (mode == MODE_STATIC || mode == MODE_STREAM);
	}

	private static boolean isSupportedEncoding(int encoding) {
		return encoding == AudioFormat.ENCODING_PCM_16BIT
			|| encoding == AudioFormat.ENCODING_PCM_8BIT
			|| encoding == AudioFormat.ENCODING_PCM_FLOAT;
	}

	private int bytesPerSample() {
		switch (audioFormat) {
			case AudioFormat.ENCODING_PCM_FLOAT:
				return 4;
			case AudioFormat.ENCODING_PCM_8BIT:
				return 1;
			default:
				return 2;
		}
	}

	private int frameSizeBytes() {
		return getChannelCount() * bytesPerSample();
	}

	private boolean isInitialized() {
		return !released && (state == STATE_INITIALIZED || state == STATE_NO_STATIC_DATA);
	}

	public static int getMinBufferSize(int sampleRateInHz, int channelConfig, int audioFormat) {
		int channels = Integer.bitCount(channelConfig);
		if (sampleRateInHz < 4000 || sampleRateInHz > 768000
				|| channels < 1 || channels > 8
				|| !isSupportedEncoding(audioFormat)) {
			return ERROR_BAD_VALUE;
		}
		return native_getMinBufferSize(sampleRateInHz, channelConfig, audioFormat);
	}

	public static int getNativeOutputSampleRate(int streamType) {
		return native_getNativeOutputSampleRate(streamType);
	}

	public static float getMinVolume() {
		return 0.0f;
	}

	public static float getMaxVolume() {
		return 1.0f;
	}

	public static boolean isDirectPlaybackSupported(AudioFormat format, AudioAttributes attributes) {
		// Output is mixed by the host server, never bitstream-direct.
		return false;
	}

	public void setPlaybackPositionUpdateListener(OnPlaybackPositionUpdateListener listener) {
		setPlaybackPositionUpdateListener(listener, null);
	}

	public void setPlaybackPositionUpdateListener(OnPlaybackPositionUpdateListener listener, Handler handler) {
		this.periodic_update_listener = listener;
		this.listener_handler = handler;
	}

	// JNI upcall from the ALSA period-elapsed handler. Delay
	// is measured with snd_pcm_delay at callback time, and
	// played frames are written-minus-queued, which is the
	// same accounting getPlaybackHeadPosition reports.
	@SuppressWarnings("unused")
	private void onPeriodElapsedNative(int delayFrames) {
		if (released)
			return;
		OnPlaybackPositionUpdateListener listener = periodic_update_listener;
		if (listener == null)
			return;
		long played = computePlayedFrames(delayFrames);
		boolean markerHit = notificationMarkerInFrames > 0 && !markerFired
			&& played >= notificationMarkerInFrames;
		boolean periodicHit = notificationPeriodInFrames > 0
			&& played >= nextPeriodicThreshold;
		if (!markerHit && !periodicHit)
			return;
		if (markerHit)
			markerFired = true;
		if (periodicHit) {
			do {
				nextPeriodicThreshold += notificationPeriodInFrames;
			} while (nextPeriodicThreshold <= played);
		}
		final boolean hitMarker = markerHit;
		Runnable dispatch = new Runnable() {
			public void run() {
				try {
					if (hitMarker)
						listener.onMarkerReached(AudioTrack.this);
					listener.onPeriodicNotification(AudioTrack.this);
				} catch (Throwable t) {
					System.out.println("AudioTrack: position listener threw: " + t);
				}
			}
		};
		Handler handler = listener_handler;
		if (handler != null)
			handler.post(dispatch);
		else
			dispatch.run();
	}

	private long computePlayedFrames(int delayFrames) {
		long delay = Math.max(0, delayFrames);
		long played = writtenFrames - delay;
		if (played < 0)
			played = 0;
		if (played > writtenFrames)
			played = writtenFrames;
		return headOffsetFrames + played;
	}

	private void resetPositionTracking() {
		writtenFrames = 0;
		markerFired = false;
		nextPeriodicThreshold = headOffsetFrames + notificationPeriodInFrames;
	}

	public int setPositionNotificationPeriod(int periodInFrames) {
		if (periodInFrames < 0)
			return ERROR_BAD_VALUE;
		notificationPeriodInFrames = periodInFrames;
		nextPeriodicThreshold = getPlaybackHeadPosition() + periodInFrames;
		return SUCCESS;
	}

	public int getPositionNotificationPeriod() {
		return notificationPeriodInFrames;
	}

	public int setNotificationMarkerPosition(int mkrInFrames) {
		if (mkrInFrames < 0)
			return ERROR_BAD_VALUE;
		notificationMarkerInFrames = mkrInFrames;
		markerFired = false;
		return SUCCESS;
	}

	public int getNotificationMarkerPosition() {
		return notificationMarkerInFrames;
	}

	public int setPlaybackHeadPosition(int headInFrames) {
		if (headInFrames < 0)
			return ERROR_BAD_VALUE;
		if (!isInitialized())
			return ERROR_INVALID_OPERATION;
		headOffsetFrames = headInFrames;
		return SUCCESS;
	}

	public void play() {
		if (!isInitialized())
			throw new IllegalStateException("Track not initialized");
		if (playbackState == PLAYSTATE_PLAYING)
			return;
		if (mode == MODE_STATIC) {
			if (playbackState == PLAYSTATE_PAUSED) {
				native_setPaused(false);
				playbackState = PLAYSTATE_PLAYING;
				return;
			}
			if (staticData == null || staticData.length == 0)
				throw new IllegalStateException("No static data written");
			writtenFrames = 0;
			int frames = staticData.length / frameSizeBytes();
			int ret = native_write(staticData, 0, frames, volume, true);
			if (ret < 0)
				throw new IllegalStateException("Failed to queue static data: " + ret);
			writtenFrames = ret;
			native_play(true);
			playbackState = PLAYSTATE_PLAYING;
			return;
		}
		if (playbackState == PLAYSTATE_PAUSED)
			native_setPaused(false);
		else
			native_play(false);
		playbackState = PLAYSTATE_PLAYING;
	}

	public void pause() {
		if (!isInitialized())
			throw new IllegalStateException("Track not initialized");
		if (playbackState == PLAYSTATE_PLAYING) {
			native_setPaused(true);
			playbackState = PLAYSTATE_PAUSED;
		}
	}

	public void stop() {
		if (!isInitialized())
			throw new IllegalStateException("Track not initialized");
		if (playbackState == PLAYSTATE_STOPPED)
			return;
		// Static data is retained on stop (AOSP semantics);
		// the device queue is discarded either way.
		native_stopPrepare();
		playbackState = PLAYSTATE_STOPPED;
		resetPositionTracking();
	}

	public void flush() {
		if (mode == MODE_STATIC || !isInitialized())
			return;
		native_stopPrepare();
		if (playbackState == PLAYSTATE_PLAYING)
			playbackState = PLAYSTATE_STOPPED;
		resetPositionTracking();
	}

	public void release() {
		if (released)
			return;
		released = true;
		periodic_update_listener = null;
		listener_handler = null;
		staticData = null;
		if (pcm_handle != 0) {
			native_release();
			pcm_handle = 0;
		}
		params = 0;
		callback_data = 0;
		state = STATE_UNINITIALIZED;
		playbackState = PLAYSTATE_STOPPED;
		writtenFrames = 0;
	}

	@Override
	protected void finalize() throws Throwable {
		try {
			release();
		} finally {
			super.finalize();
		}
	}

	public int getState() {
		return state;
	}

	protected void setState(int state) {
		this.state = state;
	}

	protected int getNativeFrameCount() {
		return getBufferSizeInFrames();
	}

	public int reloadStaticData() {
		// Static buffers live in memory here, so there is
		// no backing file to reload from.
		if (mode != MODE_STATIC || !isInitialized())
			return ERROR_INVALID_OPERATION;
		return SUCCESS;
	}

	public int write(byte[] audioData, int offsetInBytes, int sizeInBytes) {
		return write(audioData, offsetInBytes, sizeInBytes, WRITE_BLOCKING);
	}

	public int write(byte[] audioData, int offsetInBytes, int sizeInBytes, int writeMode) {
		if (audioData == null || offsetInBytes < 0 || sizeInBytes < 0
				|| offsetInBytes + sizeInBytes < 0
				|| offsetInBytes + sizeInBytes > audioData.length) {
			return ERROR_BAD_VALUE;
		}
		if (writeMode != WRITE_BLOCKING && writeMode != WRITE_NON_BLOCKING)
			return ERROR_BAD_VALUE;
		if (!isInitialized())
			return ERROR_INVALID_OPERATION;
		int frameBytes = frameSizeBytes();
		if (sizeInBytes % frameBytes != 0)
			return ERROR_BAD_VALUE;
		int frames = sizeInBytes / frameBytes;
		if (mode == MODE_STATIC) {
			appendStaticData(audioData, offsetInBytes, sizeInBytes);
			state = STATE_INITIALIZED;
			return sizeInBytes;
		}
		int ret = native_write(audioData, offsetInBytes, frames, volume, writeMode == WRITE_BLOCKING);
		if (ret > 0)
			writtenFrames += ret;
		return ret < 0 ? ret : ret * frameBytes;
	}

	public int write(short[] audioData, int offsetInShorts, int sizeInShorts) {
		return write(audioData, offsetInShorts, sizeInShorts, WRITE_BLOCKING);
	}

	public int write(short[] audioData, int offsetInShorts, int sizeInShorts, int writeMode) {
		if (audioData == null || offsetInShorts < 0 || sizeInShorts < 0
				|| offsetInShorts + sizeInShorts < 0
				|| offsetInShorts + sizeInShorts > audioData.length) {
			return ERROR_BAD_VALUE;
		}
		if (writeMode != WRITE_BLOCKING && writeMode != WRITE_NON_BLOCKING)
			return ERROR_BAD_VALUE;
		if (audioFormat != AudioFormat.ENCODING_PCM_16BIT)
			return ERROR_BAD_VALUE;
		if (!isInitialized())
			return ERROR_INVALID_OPERATION;
		int channels = getChannelCount();
		if (sizeInShorts % channels != 0)
			return ERROR_BAD_VALUE;
		int frames = sizeInShorts / channels;
		if (mode == MODE_STATIC) {
			ByteBuffer buffer = ByteBuffer.allocate(sizeInShorts * 2).order(ByteOrder.LITTLE_ENDIAN);
			buffer.asShortBuffer().put(audioData, offsetInShorts, sizeInShorts);
			appendStaticData(buffer.array(), 0, buffer.capacity());
			state = STATE_INITIALIZED;
			return sizeInShorts * 2;
		}
		int ret = native_write(audioData, offsetInShorts, frames, volume, writeMode == WRITE_BLOCKING);
		if (ret > 0)
			writtenFrames += ret;
		return ret < 0 ? ret : ret * channels * 2;
	}

	public int write(float[] audioData, int offsetInFloats, int sizeInFloats) {
		return write(audioData, offsetInFloats, sizeInFloats, WRITE_BLOCKING);
	}

	public int write(float[] audioData, int offsetInFloats, int sizeInFloats, int writeMode) {
		if (audioData == null || offsetInFloats < 0 || sizeInFloats < 0
				|| offsetInFloats + sizeInFloats < 0
				|| offsetInFloats + sizeInFloats > audioData.length) {
			return ERROR_BAD_VALUE;
		}
		if (writeMode != WRITE_BLOCKING && writeMode != WRITE_NON_BLOCKING)
			return ERROR_BAD_VALUE;
		if (audioFormat != AudioFormat.ENCODING_PCM_FLOAT)
			return ERROR_BAD_VALUE;
		if (!isInitialized())
			return ERROR_INVALID_OPERATION;
		int channels = getChannelCount();
		if (sizeInFloats % channels != 0)
			return ERROR_BAD_VALUE;
		int frames = sizeInFloats / channels;
		if (mode == MODE_STATIC) {
			ByteBuffer buffer = ByteBuffer.allocate(sizeInFloats * 4).order(ByteOrder.LITTLE_ENDIAN);
			buffer.asFloatBuffer().put(audioData, offsetInFloats, sizeInFloats);
			appendStaticData(buffer.array(), 0, buffer.capacity());
			state = STATE_INITIALIZED;
			return sizeInFloats * 4;
		}
		int ret = native_write(audioData, offsetInFloats, frames, volume, writeMode == WRITE_BLOCKING);
		if (ret > 0)
			writtenFrames += ret;
		return ret < 0 ? ret : ret * channels * 4;
	}

	public int write(ByteBuffer audioData, int sizeInBytes, int writeMode) {
		if (audioData == null || sizeInBytes < 0 || sizeInBytes > audioData.remaining())
			return ERROR_BAD_VALUE;
		byte[] copy = new byte[sizeInBytes];
		audioData.duplicate().get(copy);
		int ret = write(copy, 0, sizeInBytes, writeMode);
		if (ret > 0)
			audioData.position(audioData.position() + ret);
		return ret;
	}

	private void appendStaticData(byte[] source, int offset, int length) {
		if (staticData == null) {
			staticData = Arrays.copyOfRange(source, offset, offset + length);
			return;
		}
		int oldLength = staticData.length;
		staticData = Arrays.copyOf(staticData, oldLength + length);
		System.arraycopy(source, offset, staticData, oldLength, length);
	}

	public int getAudioSessionId() {
		return sessionId;
	}

	public int getSampleRate() {
		return sampleRateInHz;
	}

	public int getAudioFormat() {
		return audioFormat;
	}

	public int getChannelCount() {
		return channels != 0 ? channels : Integer.bitCount(channelConfig);
	}

	public int getChannelConfiguration() {
		return channelConfig;
	}

	public int getStreamType() {
		return streamType;
	}

	public int getBufferSizeInFrames() {
		return bufferSizeInBytes / frameSizeBytes();
	}

	public int getBufferCapacityInFrames() {
		return getBufferSizeInFrames();
	}

	public AudioFormat getFormat() {
		AudioFormat format = new AudioFormat();
		format.sampleRate = sampleRateInHz;
		format.channelMask = channelConfig;
		format.encoding = audioFormat;
		return format;
	}

	public AudioAttributes getAudioAttributes() {
		return audioAttributes;
	}

	public boolean isOffloadedPlayback() {
		return false;
	}

	public int getOffloadDelay() {
		return 0;
	}

	public int getOffloadPadding() {
		return 0;
	}

	public void setOffloadDelayPadding(int offloadDelay, int offloadPadding) {
		// Not offloaded on this backend; nothing to pad.
	}

	public void setOffloadEndOfStream() {
		// Not offloaded on this backend; stream end is
		// reached by draining through flush/stop.
	}

	public AudioDeviceInfo getPreferredDevice() {
		// Routing selection is unsupported, so no device
		// is ever preferred (setPreferredDevice says so).
		return null;
	}

	public boolean setPreferredDevice(AudioDeviceInfo device) {
		return false;
	}

	public AudioDeviceInfo getRoutedDevice() {
		AudioDeviceInfo[] outputs = new AudioManager().getDevices(AudioManager.GET_DEVICES_OUTPUTS);
		return outputs.length > 0 ? outputs[0] : null;
	}

	public List<AudioDeviceInfo> getRoutedDevices() {
		return Arrays.asList(new AudioManager().getDevices(AudioManager.GET_DEVICES_OUTPUTS));
	}

	public int setStereoVolume(float leftVolume, float rightVolume) {
		if (leftVolume < 0.0f || leftVolume > 1.0f || rightVolume < 0.0f || rightVolume > 1.0f)
			return ERROR_BAD_VALUE;
		this.volume = (leftVolume + rightVolume) / 2;
		return SUCCESS;
	}

	public int setVolume(float volume) {
		if (volume < 0.0f || volume > 1.0f)
			return ERROR_BAD_VALUE;
		this.volume = volume;
		return SUCCESS;
	}

	public int getPlayState() {
		return playbackState;
	}

	public int getPlaybackHeadPosition() {
		if (!isInitialized())
			return (int) headOffsetFrames;
		int delay = pcm_handle != 0 ? native_getDelayFrames() : 0;
		long played = computePlayedFrames(delay);
		return played > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) played;
	}

	public int getUnderrunCount() {
		return underrunCount;
	}

	public boolean getTimestamp(AudioTimestamp timestamp) {
		if (timestamp == null || !isInitialized())
			return false;
		long nanoTime = native_getTimestampNano();
		if (nanoTime < 0)
			return false;
		timestamp.framePosition = getPlaybackHeadPosition();
		timestamp.nanoTime = nanoTime;
		return true;
	}

	public int getStartThresholdInFrames() {
		return startThresholdInFrames;
	}

	public int setStartThresholdInFrames(int startThresholdInFrames) {
		if (startThresholdInFrames < 0)
			return ERROR_BAD_VALUE;
		if (!isInitialized())
			return ERROR_INVALID_OPERATION;
		if (!native_setStartThreshold(startThresholdInFrames))
			return ERROR_INVALID_OPERATION;
		this.startThresholdInFrames = startThresholdInFrames;
		return SUCCESS;
	}

	public int getPlaybackRate() {
		return sampleRateInHz;
	}

	public int setPlaybackRate(int playbackRate) {
		if (playbackRate == sampleRateInHz)
			return SUCCESS;
		// The ALSA default device resamples to its own
		// rate; claiming a pitch shift we cannot do would
		// be a lie, so report the real failure.
		System.out.println("AudioTrack: playback rate " + playbackRate + " unsupported");
		return ERROR_INVALID_OPERATION;
	}

	public int getPerformanceMode() {
		return performanceMode;
	}

	public int setLoopPoints(int channelMask, int startInFrames, int loopEndInFrames) {
		// Loop-point replay is handled by the caller in
		// stream mode on this backend; say so with the
		// defined error instead of accepting silently.
		System.out.println("AudioTrack: loop points unsupported on this backend");
		return ERROR_INVALID_OPERATION;
	}

	public int attachAuxEffect(int effectId) {
		return ERROR_INVALID_OPERATION;
	}

	public int setAuxEffectSendLevel(float level) {
		return ERROR_INVALID_OPERATION;
	}

	public int getDualMonoMode() {
		return DUAL_MONO_MODE_OFF;
	}

	public boolean setDualMonoMode(int dualMonoMode) {
		return dualMonoMode == DUAL_MONO_MODE_OFF;
	}

	public float getAudioDescriptionMixLeveldB() {
		return 0.0f;
	}

	public boolean setAudioDescriptionMixLeveldB(float levelDb) {
		return levelDb == 0.0f;
	}

	private native boolean native_constructor(int streamType, int sampleRateInHz, int num_channels, int audioFormat, int bufferSizeInBytes, int mode, int performanceMode);

	private native void native_play(boolean lowStartThreshold);

	private native void native_setPaused(boolean paused);

	private native boolean native_stopPrepare();

	private native boolean native_release();

	private native int native_getDelayFrames();

	private native long native_getTimestampNano();

	private native boolean native_setStartThreshold(int startThresholdInFrames);

	private native int native_write(byte[] audioData, int offsetInBytes, int framesToWrite, float volume, boolean blocking);

	private native int native_write(short[] audioData, int offsetInShorts, int framesToWrite, float volume, boolean blocking);

	private native int native_write(float[] audioData, int offsetInFloats, int framesToWrite, float volume, boolean blocking);

	private static native int native_getMinBufferSize(int sampleRateInHz, int channelConfig, int audioFormat);

	private static native int native_getNativeOutputSampleRate(int streamType);

	public static class Builder {
		private AudioAttributes mAttributes;
		private AudioFormat mFormat;
		private int mBufferSizeInBytes;
		private int mTransferMode;
		private int mPerformanceMode = PERFORMANCE_MODE_NONE;

		public Builder() {}

		public AudioTrack build() {
			if (mAttributes == null)
				throw new IllegalArgumentException("AudioAttributes not set");
			if (mFormat == null)
				throw new IllegalArgumentException("AudioFormat not set");
			if (mBufferSizeInBytes <= 0)
				throw new IllegalArgumentException("Buffer size not set");
			return new AudioTrack(mAttributes, mFormat, mBufferSizeInBytes, mTransferMode, 0, mPerformanceMode);
		}

		public Builder setAudioAttributes(AudioAttributes attributes) {
			mAttributes = attributes;
			return this;
		}

		public Builder setAudioFormat(AudioFormat format) {
			mFormat = format;
			return this;
		}

		public Builder setBufferSizeInBytes(int bufferSizeInBytes) {
			mBufferSizeInBytes = bufferSizeInBytes;
			return this;
		}

		public Builder setTransferMode(int mode) {
			mTransferMode = mode;
			return this;
		}

		public Builder setPerformanceMode(int performanceMode) {
			mPerformanceMode = performanceMode;
			return this;
		}
	}
}
