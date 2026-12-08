package android.media;

import android.atl.ATLLoadedApp;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.os.Environment;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/* Low-latency sound effects over per-play GtkMediaStreams.
 * Each play() gets a fresh stream (so a sound can overlap
 * itself), tracked Java-side for admission by priority and
 * pause/resume/stop by stream id. Playback rate is not
 * supported by GtkMediaStream and is logged, not faked. */
public class SoundPool {

	private long nativePool;
	private final int maxStreams;
	private final int streamType;
	private AudioAttributes audioAttributes;
	private OnLoadCompleteListener loadListener;
	private boolean released;
	private boolean autoPaused;

	private static class StreamInfo {
		int soundId;
		int priority;
		boolean paused;
	}

	private final Map<Integer, StreamInfo> activeStreams = new HashMap<Integer, StreamInfo>();

	public interface OnLoadCompleteListener {
		void onLoadComplete(SoundPool soundPool, int sampleId, int status);
	}

	public SoundPool(int maxStreams, int streamType, int srcQuality) {
		this.maxStreams = maxStreams;
		this.streamType = streamType;
		nativePool = native_constructor();
	}

	private SoundPool(int maxStreams, AudioAttributes attributes) {
		this.maxStreams = maxStreams;
		this.streamType = attributes != null ? attributes.streamType : AudioManager.STREAM_MUSIC;
		this.audioAttributes = attributes;
		nativePool = native_constructor();
	}


	private void checkReleased(String method) {
		if (released)
			throw new IllegalStateException("SoundPool has been released");
	}

	public int load(AssetFileDescriptor afd, int priority) throws IOException {
		checkReleased("load");
		String packageCodePath = ATLLoadedApp.getPrimaryApplication().pkg.applicationInfo.sourceDir;
		AssetManager.extractFromAPK(packageCodePath, afd.fileName, afd.fileName);
		String path = Environment.getExternalStorageDirectory().getPath() + "/" + afd.fileName;
		return nativeLoad(nativePool, path);
	}

	public int load(Context context, int resId, int priority) throws IOException {
		checkReleased("load");
		String fileName = context.getResources().getString(resId);
		AssetManager.extractFromAPK(context.getPackageCodePath(), fileName, fileName);
		String path = Environment.getExternalStorageDirectory().getPath() + "/" + fileName;
		return nativeLoad(nativePool, path);
	}

	public int load(String path, int priority) {
		checkReleased("load");
		return nativeLoad(nativePool, path);
	}

	public int load(FileDescriptor fd, long offset, long length, int priority) throws IOException {
		checkReleased("load");
		File temp = File.createTempFile("oncroc-soundpool-", ".tmp");
		try (InputStream in = new FileInputStream(fd);
		     OutputStream out = new FileOutputStream(temp)) {
			byte[] buffer = new byte[8192];
			long remaining = length;
			long toSkip = offset;
			while (toSkip > 0) {
				long skipped = in.skip(toSkip);
				if (skipped <= 0) {
					if (in.read() == -1)
						break;
					skipped = 1;
				}
				toSkip -= skipped;
			}
			while (remaining > 0) {
				int read = in.read(buffer, 0, (int) Math.min(buffer.length, remaining));
				if (read == -1)
					break;
				out.write(buffer, 0, read);
				remaining -= read;
			}
		}
		return nativeLoad(nativePool, temp.getAbsolutePath());
	}

	public void setOnLoadCompleteListener(OnLoadCompleteListener listener) {
		loadListener = listener;
	}

	// JNI upcall from the per-sound probe stream.
	@SuppressWarnings("unused")
	private void onLoadCompleteNative(int soundId, int status) {
		OnLoadCompleteListener listener = loadListener;
		if (listener != null)
			listener.onLoadComplete(this, soundId, status);
	}

	// JNI upcall when a play stream ends.
	@SuppressWarnings("unused")
	private void onStreamEndedNative(int streamId) {
		synchronized (activeStreams) {
			activeStreams.remove(streamId);
		}
	}

	public final int play(int soundID, float leftVolume, float rightVolume, int priority,
	                      int loop, float rate) {
		if (released)
			return 0;
		if (rate != 1.0f)
			System.out.println("SoundPool: playback rate " + rate + " unsupported in ATL, playing at 1.0");
		synchronized (activeStreams) {
			if (maxStreams > 0 && activeStreams.size() >= maxStreams) {
				Integer lowestId = null;
				int lowestPriority = Integer.MAX_VALUE;
				for (Map.Entry<Integer, StreamInfo> entry : activeStreams.entrySet()) {
					if (entry.getValue().priority < lowestPriority) {
						lowestPriority = entry.getValue().priority;
						lowestId = entry.getKey();
					}
				}
				if (lowestId == null || priority <= lowestPriority)
					return 0;
				nativeStop(nativePool, lowestId);
				activeStreams.remove(lowestId);
			}
		}
		float volume = Math.max(0.0f, Math.min(1.0f, (leftVolume + rightVolume) / 2.0f));
		int streamId = nativePlay(nativePool, soundID, volume, loop != 0);
		if (streamId == 0)
			return 0;
		StreamInfo info = new StreamInfo();
		info.soundId = soundID;
		info.priority = priority;
		synchronized (activeStreams) {
			activeStreams.put(streamId, info);
		}
		return streamId;
	}

	public void pause(int streamId) {
		synchronized (activeStreams) {
			StreamInfo info = activeStreams.get(streamId);
			if (info == null)
				return;
			info.paused = true;
		}
		nativePause(nativePool, streamId);
	}

	public void resume(int streamId) {
		synchronized (activeStreams) {
			StreamInfo info = activeStreams.get(streamId);
			if (info == null)
				return;
			info.paused = false;
		}
		nativeResume(nativePool, streamId);
	}

	public void stop(int streamId) {
		synchronized (activeStreams) {
			if (activeStreams.remove(streamId) == null)
				return;
		}
		nativeStop(nativePool, streamId);
	}

	public void setVolume(int streamId, float leftVolume, float rightVolume) {
		float volume = Math.max(0.0f, Math.min(1.0f, (leftVolume + rightVolume) / 2.0f));
		nativeSetVolume(nativePool, streamId, volume);
	}

	public void setLoop(int streamId, int loop) {
		nativeSetLooping(nativePool, streamId, loop != 0);
	}

	public void setPriority(int streamId, int priority) {
		synchronized (activeStreams) {
			StreamInfo info = activeStreams.get(streamId);
			if (info != null)
				info.priority = priority;
		}
	}

	public void setRate(int streamId, float rate) {
		System.out.println("SoundPool: playback rate " + rate + " unsupported in ATL");
	}

	public boolean unload(int soundId) {
		synchronized (activeStreams) {
			Iterator<Map.Entry<Integer, StreamInfo>> it =
				activeStreams.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<Integer, StreamInfo> entry = it.next();
				if (entry.getValue().soundId == soundId) {
					nativeStop(nativePool, entry.getKey());
					it.remove();
				}
			}
		}
		return nativeUnload(nativePool, soundId);
	}

	public void autoPause() {
		synchronized (activeStreams) {
			for (Map.Entry<Integer, StreamInfo> entry : activeStreams.entrySet()) {
				if (!entry.getValue().paused) {
					entry.getValue().paused = true;
					nativePause(nativePool, entry.getKey());
				}
			}
			autoPaused = true;
		}
	}

	public void autoResume() {
		if (!autoPaused)
			return;
		synchronized (activeStreams) {
			for (Map.Entry<Integer, StreamInfo> entry : activeStreams.entrySet()) {
				if (entry.getValue().paused) {
					entry.getValue().paused = false;
					nativeResume(nativePool, entry.getKey());
				}
			}
			autoPaused = false;
		}
	}

	public void release() {
		if (released)
			return;
		released = true;
		synchronized (activeStreams) {
			activeStreams.clear();
		}
		loadListener = null;
		if (nativePool != 0) {
			nativeRelease(nativePool);
			nativePool = 0;
		}
	}

	public static class Builder {
		private AudioAttributes attributes;
		private int maxStreams = 0;

		public Builder setAudioAttributes(AudioAttributes attributes) {
			this.attributes = attributes;
			return this;
		}

		public Builder setMaxStreams(int maxStreams) {
			this.maxStreams = maxStreams;
			return this;
		}

		public SoundPool build() {
			return new SoundPool(maxStreams, attributes);
		}
	}

	private native long native_constructor();
	private static native int nativeLoad(long nativePool, String path);
	private static native int nativePlay(long nativePool, int soundId, float volume, boolean looping);
	private static native void nativePause(long nativePool, int streamId);
	private static native void nativeResume(long nativePool, int streamId);
	private static native void nativeStop(long nativePool, int streamId);
	private static native void nativeSetVolume(long nativePool, int streamId, float volume);
	private static native void nativeSetLooping(long nativePool, int streamId, boolean looping);
	private static native boolean nativeUnload(long nativePool, int soundId);
	private static native void nativeRelease(long nativePool);
}
