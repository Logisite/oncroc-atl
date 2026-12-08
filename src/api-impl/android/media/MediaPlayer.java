package android.media;

import android.atl.annotation.Export;
import android.content.Context;
import android.net.Uri;
import java.io.File;
import java.io.FileDescriptor;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;

/* Media playback over GtkMediaStream. State machine follows
 * AOSP (Idle/Initialized/Prepared/Started/Paused/Stopped/
 * PlaybackCompleted/End) with IllegalStateException on
 * invalid transitions. Prepared/seek/error/completion
 * callbacks arrive from GTK signals on the main loop. */
public class MediaPlayer {

	public interface OnCompletionListener {
		@Export
		void onCompletion(MediaPlayer media_player);
	}

	public interface OnErrorListener {
		boolean onError(MediaPlayer mp, int what, int extra);
	}

	public interface OnPreparedListener {
		void onPrepared(MediaPlayer mp);
	}

	public interface OnBufferingUpdateListener {
		void onBufferingUpdate(MediaPlayer mp, int percent);
	}

	public interface OnInfoListener {
		boolean onInfo(MediaPlayer mp, int what, int extra);
	}

	public interface OnSeekCompleteListener {
		void onSeekComplete(MediaPlayer mp);
	}

	public interface OnVideoSizeChangedListener {
		void onVideoSizeChanged(MediaPlayer mp, int width, int height);
	}

	public interface MediaPlayerControl {
		void start();
		void pause();
		int getDuration();
		int getCurrentPosition();
		void seekTo(int pos);
		boolean isPlaying();
		int getBufferPercentage();
		boolean canPause();
		boolean canSeekBackward();
		boolean canSeekForward();
		int getAudioSessionId();
	}

	private enum State { IDLE, INITIALIZED, PREPARED, STARTED, PAUSED, STOPPED, COMPLETED, END, ERROR }

	private long gtk_media_stream;
	private State state = State.IDLE;
	private boolean looping;
	private float leftVolume = 1.0f;
	private float rightVolume = 1.0f;
	private AudioAttributes audioAttributes;
	private int audioStreamType = AudioManager.STREAM_MUSIC;

	private OnCompletionListener completionListener;
	private OnErrorListener errorListener;
	private OnPreparedListener preparedListener;
	private OnBufferingUpdateListener bufferingListener;
	private OnInfoListener infoListener;
	private OnSeekCompleteListener seekCompleteListener;
	private OnVideoSizeChangedListener videoSizeListener;

	public MediaPlayer() {
	}

	public static MediaPlayer create(Context context, int resId) {
		try {
			InputStream in = context.getResources().openRawResource(resId);
			if (in == null)
				return null;
			File temp = File.createTempFile("oncroc-media-", ".tmp", context.getCacheDir());
			OutputStream out = new java.io.FileOutputStream(temp);
			byte[] buffer = new byte[8192];
			int read;
			while ((read = in.read(buffer)) != -1)
				out.write(buffer, 0, read);
			out.close();
			in.close();
			MediaPlayer player = new MediaPlayer();
			player.setDataSource(temp.getAbsolutePath());
			player.prepare();
			return player;
		} catch (Exception e) {
			return null;
		}
	}

	private void requireState(String method, State... allowed) {
		for (State candidate : allowed)
			if (state == candidate)
				return;
		throw new IllegalStateException(method + " called in state " + state);
	}

	public void setDataSource(String path) throws IOException {
		if (path == null)
			throw new IOException("path must not be null");
		requireState("setDataSource", State.IDLE);
		gtk_media_stream = native_setDataSource(path);
		if (gtk_media_stream == 0)
			throw new IOException("Failed to load media from " + path);
		state = State.INITIALIZED;
	}

	public void setDataSource(Context context, Uri uri) throws IOException {
		if (uri == null)
			throw new IOException("uri must not be null");
		requireState("setDataSource", State.IDLE);
		String scheme = uri.getScheme();
		if ("http".equals(scheme) || "https".equals(scheme)) {
			gtk_media_stream = native_setDataSource(uri.toString());
		} else {
			String path = uri.getPath();
			if (path == null)
				throw new IOException("Cannot resolve path for uri " + uri);
			gtk_media_stream = native_setDataSource(path);
		}
		if (gtk_media_stream == 0)
			throw new IOException("Failed to load media from " + uri);
		state = State.INITIALIZED;
	}

	public void setDataSource(Context context, Uri uri, Map<String, String> headers)
	        throws IOException {
		if (headers != null && !headers.isEmpty())
			throw new IOException("Custom media headers are not supported in ATL");
		setDataSource(context, uri);
	}

	public void setDataSource(FileDescriptor src, long offset, long length) throws IOException {
		throw new IOException("FileDescriptor media sources are not supported in ATL");
	}

	public void prepare() throws IOException {
		requireState("prepare", State.INITIALIZED);
		native_prepare(gtk_media_stream);
		state = State.PREPARED;
		if (preparedListener != null)
			preparedListener.onPrepared(this);
	}

	public void prepareAsync() {
		requireState("prepareAsync", State.INITIALIZED);
		// GtkMediaStream loads asynchronously by itself; the
		// prepared signal transitions us and notifies.
		state = State.PREPARED;
	}

	// JNI upcall: GtkMediaStream finished loading.
	@Export
	private void onPreparedNative(long stream) {
		if (stream != gtk_media_stream || state == State.END)
			return;
		state = State.PREPARED;
		if (preparedListener != null)
			preparedListener.onPrepared(this);
	}

	// JNI upcall: playback reached the end.
	@Export
	private void onPlaybackCompletedNative(long stream) {
		if (stream != gtk_media_stream || state == State.END)
			return;
		if (state == State.STARTED || state == State.PAUSED)
			state = State.COMPLETED;
		if (completionListener != null)
			completionListener.onCompletion(this);
	}

	// JNI upcall: a seek finished.
	@Export
	private void onSeekCompleteNative(long stream) {
		if (stream == gtk_media_stream && seekCompleteListener != null)
			seekCompleteListener.onSeekComplete(this);
	}

	// JNI upcall: the stream reported an error.
	@Export
	private void onErrorNative(long stream) {
		if (stream != gtk_media_stream || state == State.END || state == State.ERROR)
			return;
		state = State.ERROR;
		if (errorListener != null)
			errorListener.onError(this, 1, 0);
	}

	public void start() {
		requireState("start", State.PREPARED, State.STARTED, State.PAUSED, State.COMPLETED);
		native_start(gtk_media_stream);
		state = State.STARTED;
	}

	public void pause() {
		requireState("pause", State.STARTED, State.PAUSED);
		native_pause(gtk_media_stream);
		state = State.PAUSED;
	}

	public void stop() {
		requireState("stop", State.PREPARED, State.STARTED, State.PAUSED,
			State.COMPLETED, State.STOPPED);
		native_stop(gtk_media_stream);
		state = State.STOPPED;
	}

	public void seekTo(int msec) {
		requireState("seekTo", State.PREPARED, State.STARTED, State.PAUSED, State.COMPLETED);
		native_seek(gtk_media_stream, msec * 1000L);
		if (state == State.COMPLETED)
			state = State.PAUSED;
	}

	public boolean isPlaying() {
		return state == State.STARTED && gtk_media_stream != 0 && native_isPlaying(gtk_media_stream);
	}

	public int getDuration() {
		requireState("getDuration", State.PREPARED, State.STARTED, State.PAUSED,
			State.COMPLETED, State.STOPPED);
		if (gtk_media_stream == 0)
			return -1;
		return native_getDuration(gtk_media_stream);
	}

	public int getCurrentPosition() {
		requireState("getCurrentPosition", State.PREPARED, State.STARTED, State.PAUSED,
			State.COMPLETED, State.STOPPED);
		if (gtk_media_stream == 0)
			return -1;
		return native_getCurrentPosition(gtk_media_stream);
	}

	public int getAudioSessionId() {
		return 0;
	}

	public void setLooping(boolean looping) {
		this.looping = looping;
		if (gtk_media_stream != 0)
			native_setLooping(gtk_media_stream, looping);
	}

	public boolean isLooping() {
		return looping;
	}

	public void setVolume(float leftVolume, float rightVolume) {
		this.leftVolume = leftVolume;
		this.rightVolume = rightVolume;
		if (gtk_media_stream != 0)
			native_setVolume(gtk_media_stream, (leftVolume + rightVolume) / 2.0f);
	}

	public void reset() {
		if (gtk_media_stream != 0) {
			native_release(gtk_media_stream);
			gtk_media_stream = 0;
		}
		state = State.IDLE;
	}

	public void release() {
		if (state == State.END)
			return;
		if (gtk_media_stream != 0) {
			native_release(gtk_media_stream);
			gtk_media_stream = 0;
		}
		state = State.END;
		completionListener = null;
		errorListener = null;
		preparedListener = null;
		bufferingListener = null;
		infoListener = null;
		seekCompleteListener = null;
		videoSizeListener = null;
	}

	public void setOnCompletionListener(OnCompletionListener listener) {
		completionListener = listener;
	}

	public void setOnErrorListener(OnErrorListener listener) {
		errorListener = listener;
	}

	public void setOnPreparedListener(OnPreparedListener listener) {
		preparedListener = listener;
	}

	public void setOnBufferingUpdateListener(OnBufferingUpdateListener listener) {
		bufferingListener = listener;
	}

	public void setOnInfoListener(OnInfoListener listener) {
		infoListener = listener;
	}

	public void setOnSeekCompleteListener(OnSeekCompleteListener listener) {
		seekCompleteListener = listener;
	}

	public void setOnVideoSizeChangedListener(OnVideoSizeChangedListener listener) {
		videoSizeListener = listener;
	}

	public void setAudioAttributes(AudioAttributes attributes) {
		audioAttributes = attributes;
	}

	public AudioAttributes getAudioAttributes() {
		return audioAttributes;
	}

	public void setAudioStreamType(int streamType) {
		audioStreamType = streamType;
	}

	public void setWakeMode(Context context, int mode) {
		// Wake locks belong to the host power daemon; no-op
		// is wrong to fake, so this is simply not modelled.
	}

	public static native void native_prepare(long gtk_media_stream);
	public native long native_setDataSource(String path);
	public static native void native_setOnCompletionListener(long gtk_media_stream, MediaPlayer.OnCompletionListener listener);
	public static native void native_start(long gtk_media_stream);
	public static native void native_pause(long gtk_media_stream);
	public static native void native_stop(long gtk_media_stream);
	public static native void native_seek(long gtk_media_stream, long micros);
	public static native boolean native_isPlaying(long gtk_media_stream);
	public static native void native_setLooping(long gtk_media_stream, boolean looping);
	public static native void native_setVolume(long gtk_media_stream, float volume);
	public static native void native_release(long gtk_media_stream);
	public static native int native_getDuration(long gtk_media_stream);
	public static native int native_getCurrentPosition(long gtk_media_stream);
}
