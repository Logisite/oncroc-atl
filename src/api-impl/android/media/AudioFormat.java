package android.media;

public class AudioFormat {

	public static final int CHANNEL_INVALID = 0;
	public static final int CHANNEL_OUT_MONO = 4;
	public static final int CHANNEL_OUT_STEREO = 12;

	public static final int ENCODING_PCM_16BIT = 2;
	public static final int ENCODING_PCM_8BIT = 3;
	public static final int ENCODING_PCM_FLOAT = 4;
	public static final int ENCODING_PCM_24BIT_PACKED = 21;
	public static final int ENCODING_PCM_32BIT = 22;

	int sampleRate = 44100;
	int channelMask;
	int encoding;

	public int getSampleRate() {
		return sampleRate;
	}

	public int getChannelMask() {
		return channelMask;
	}

	public int getChannelCount() {
		return Integer.bitCount(channelMask);
	}

	public int getEncoding() {
		return encoding;
	}

	public static class Builder {

		private AudioFormat audioFormat = new AudioFormat();

		public Builder setSampleRate(int sampleRate) {
			audioFormat.sampleRate = sampleRate;
			return this;
		}

		public Builder setChannelMask(int channelMask) {
			audioFormat.channelMask = channelMask;
			return this;
		}

		public Builder setEncoding(int encoding) {
			audioFormat.encoding = encoding;
			return this;
		}

		public AudioFormat build() {
			return audioFormat;
		}
	}
}
