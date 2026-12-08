package android.media;

public class AudioAttributes {

	public static final int USAGE_UNKNOWN = 0;
	public static final int USAGE_MEDIA = 1;

	public static final int CONTENT_TYPE_UNKNOWN = 0;
	public static final int CONTENT_TYPE_MUSIC = 1;
	public static final int CONTENT_TYPE_MOVIE = 2;
	public static final int CONTENT_TYPE_SONIFICATION = 3;
	public static final int CONTENT_TYPE_SPEECH = 4;

	int streamType;
	private int usage;
	private int contentType;
	private int flags;

	public int getFlags() {
		return flags;
	}

	public int getUsage() {
		return usage;
	}

	public int getContentType() {
		return contentType;
	}

	public static class Builder {

		private final AudioAttributes attributes = new AudioAttributes();

		public Builder setContentType(int contentType) {
			attributes.contentType = contentType;
			return this;
		}

		public Builder setUsage(int usage) {
			attributes.usage = usage;
			return this;
		}

		public Builder setFlags(int flags) {
			attributes.flags = flags;
			return this;
		}

		public Builder setLegacyStreamType(int streamType) {
			attributes.streamType = streamType;
			return this;
		}

		public AudioAttributes build() {
			return attributes;
		}
	}
}
