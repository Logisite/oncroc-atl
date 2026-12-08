package android.media;

/* Output timestamp filled by AudioTrack.getTimestamp:
 * framePosition is the playback head in frames, nanoTime
 * is the corresponding monotonic clock reading. */
public class AudioTimestamp {
	public long framePosition;
	public long nanoTime;
}
