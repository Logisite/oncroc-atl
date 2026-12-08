#include <gtk/gtk.h>

#include "../defines.h"
#include "../util.h"
#include "../generated_headers/android_media_MediaPlayer.h"

static void call_player_void(JNIEnv *env, jobject player, const char *method_name)
{
	jclass cls = (*env)->GetObjectClass(env, player);
	jmethodID mid = (*env)->GetMethodID(env, cls, method_name, "(J)V");

	if (mid) {
		(*env)->CallVoidMethod(env, player, mid, (jlong)0);
		if ((*env)->ExceptionCheck(env))
			(*env)->ExceptionClear(env);
	}
}

static jobject get_player(GtkMediaStream *media_stream)
{
	return (jobject)g_object_get_data(G_OBJECT(media_stream), "media_player");
}

static void on_prepared(GtkMediaStream *media_stream, GParamSpec *pspec, gpointer user_data)
{
	JNIEnv *env = get_jni_env();
	jobject player = get_player(media_stream);

	if (!player)
		return;
	if (gtk_media_stream_get_error(media_stream) != NULL)
		call_player_void(env, player, "onErrorNative");
	else
		call_player_void(env, player, "onPreparedNative");
}

static void on_ended(GtkMediaStream *media_stream, GParamSpec *pspec, gpointer user_data)
{
	JNIEnv *env = get_jni_env();
	jobject player = get_player(media_stream);

	if (player)
		call_player_void(env, player, "onPlaybackCompletedNative");
}

static void on_seeking(GtkMediaStream *media_stream, GParamSpec *pspec, gpointer user_data)
{
	JNIEnv *env = get_jni_env();
	jobject player;

	if (gtk_media_stream_is_seeking(media_stream))
		return;
	player = get_player(media_stream);
	if (player)
		call_player_void(env, player, "onSeekCompleteNative");
}

static void on_error(GtkMediaStream *media_stream, GParamSpec *pspec, gpointer user_data)
{
	JNIEnv *env = get_jni_env();
	jobject player = get_player(media_stream);

	if (player && gtk_media_stream_get_error(media_stream) != NULL)
		call_player_void(env, player, "onErrorNative");
}

JNIEXPORT jlong JNICALL Java_android_media_MediaPlayer_native_1setDataSource(JNIEnv *env, jobject this, jstring path_jstr)
{
	const char *path = _CSTRING(path_jstr);
	GtkMediaStream *media_stream;

	if (path && (g_str_has_prefix(path, "http://") || g_str_has_prefix(path, "https://")
			|| g_str_has_prefix(path, "file://"))) {
		GFile *file = g_file_new_for_uri(path);

		media_stream = gtk_media_file_new_for_file(file);
		g_object_unref(file);
	}
	else
		media_stream = gtk_media_file_new_for_filename(path ? path : "");
	if (!media_stream)
		return 0;
	g_object_set_data(G_OBJECT(media_stream), "media_player", _REF(this));
	g_signal_connect(media_stream, "notify::prepared", G_CALLBACK(on_prepared), NULL);
	g_signal_connect(media_stream, "notify::ended", G_CALLBACK(on_ended), NULL);
	g_signal_connect(media_stream, "notify::seeking", G_CALLBACK(on_seeking), NULL);
	g_signal_connect(media_stream, "notify::error", G_CALLBACK(on_error), NULL);
	return _INTPTR(media_stream);
}

JNIEXPORT void JNICALL Java_android_media_MediaPlayer_native_1setOnCompletionListener(JNIEnv *env, jclass this, jlong media_stream_ptr, jobject listener)
{
	/* Completion is delivered by the ended signal wired at
	 * setDataSource time; the listener lives in Java. */
}

JNIEXPORT void JNICALL Java_android_media_MediaPlayer_native_1prepare(JNIEnv *env, jclass this, jlong media_stream_ptr)
{
	GtkMediaStream *media_stream = _PTR(media_stream_ptr);

	if (!media_stream)
		return;
	if (!gtk_media_stream_is_prepared(media_stream)) {
		/* GtkMediaStream has no synchronous prepare; force
		 * the prepared state the way the old code did. */
		gtk_media_stream_stream_prepared(media_stream, true, true, false, 0);
	}
}

JNIEXPORT void JNICALL Java_android_media_MediaPlayer_native_1start(JNIEnv *env, jclass this, jlong media_stream_ptr)
{
	GtkMediaStream *media_stream = _PTR(media_stream_ptr);

	if (!media_stream)
		return;
	gtk_media_stream_set_muted(media_stream, false);
	gtk_media_stream_play(media_stream);
}

JNIEXPORT void JNICALL Java_android_media_MediaPlayer_native_1pause(JNIEnv *env, jclass this, jlong media_stream_ptr)
{
	GtkMediaStream *media_stream = _PTR(media_stream_ptr);

	if (media_stream)
		gtk_media_stream_pause(media_stream);
}

JNIEXPORT void JNICALL Java_android_media_MediaPlayer_native_1stop(JNIEnv *env, jclass this, jlong media_stream_ptr)
{
	GtkMediaStream *media_stream = _PTR(media_stream_ptr);

	if (!media_stream)
		return;
	gtk_media_stream_pause(media_stream);
	gtk_media_stream_seek(media_stream, 0);
}

JNIEXPORT void JNICALL Java_android_media_MediaPlayer_native_1seek(JNIEnv *env, jclass this, jlong media_stream_ptr, jlong micros)
{
	GtkMediaStream *media_stream = _PTR(media_stream_ptr);

	if (media_stream)
		gtk_media_stream_seek(media_stream, (gint64)micros);
}

JNIEXPORT jboolean JNICALL Java_android_media_MediaPlayer_native_1isPlaying(JNIEnv *env, jclass this, jlong media_stream_ptr)
{
	GtkMediaStream *media_stream = _PTR(media_stream_ptr);

	return media_stream ? gtk_media_stream_get_playing(media_stream) : FALSE;
}

JNIEXPORT void JNICALL Java_android_media_MediaPlayer_native_1setLooping(JNIEnv *env, jclass this, jlong media_stream_ptr, jboolean looping)
{
	GtkMediaStream *media_stream = _PTR(media_stream_ptr);

	if (media_stream)
		gtk_media_stream_set_loop(media_stream, looping);
}

JNIEXPORT void JNICALL Java_android_media_MediaPlayer_native_1setVolume(JNIEnv *env, jclass this, jlong media_stream_ptr, jfloat volume)
{
	GtkMediaStream *media_stream = _PTR(media_stream_ptr);

	if (media_stream)
		gtk_media_stream_set_volume(media_stream, (gdouble)volume);
}

JNIEXPORT void JNICALL Java_android_media_MediaPlayer_native_1release(JNIEnv *env, jclass this, jlong media_stream_ptr)
{
	GtkMediaStream *media_stream = _PTR(media_stream_ptr);
	jobject player;

	if (!media_stream)
		return;
	player = get_player(media_stream);
	g_object_unref(media_stream);
	if (player)
		(*env)->DeleteGlobalRef(env, player);
}

JNIEXPORT jint JNICALL Java_android_media_MediaPlayer_native_1getDuration(JNIEnv *env, jclass this, jlong media_stream_ptr)
{
	GtkMediaStream *media_stream = _PTR(media_stream_ptr);

	if (!media_stream)
		return -1;
	return (jint)(gtk_media_stream_get_duration(media_stream) / 1000);
}

JNIEXPORT jint JNICALL Java_android_media_MediaPlayer_native_1getCurrentPosition(JNIEnv *env, jclass this, jlong media_stream_ptr)
{
	GtkMediaStream *media_stream = _PTR(media_stream_ptr);

	if (!media_stream)
		return -1;
	return (jint)(gtk_media_stream_get_timestamp(media_stream) / 1000);
}
