#include <gtk/gtk.h>
#include <string.h>

#include "../defines.h"
#include "../util.h"
#include "../generated_headers/android_media_SoundPool.h"

typedef struct {
	char *path;
} SoundEntry;

typedef struct {
	GtkMediaStream *stream;
} PlayEntry;

typedef struct {
	GArray *sounds; /* SoundEntry, index = soundId - 1 */
	GArray *plays;  /* PlayEntry, index = streamId - 1 */
	int next_stream_id;
	jobject java_pool;
} SoundPoolState;

static void call_pool_void(JNIEnv *env, jobject pool, const char *method_name, jint arg)
{
	jclass cls = (*env)->GetObjectClass(env, pool);
	jmethodID mid = (*env)->GetMethodID(env, cls, method_name, "(I)V");

	if (mid) {
		(*env)->CallVoidMethod(env, pool, mid, arg);
		if ((*env)->ExceptionCheck(env))
			(*env)->ExceptionClear(env);
	}
}

static void call_pool_void2(JNIEnv *env, jobject pool, const char *method_name, jint a, jint b)
{
	jclass cls = (*env)->GetObjectClass(env, pool);
	jmethodID mid = (*env)->GetMethodID(env, cls, method_name, "(II)V");

	if (mid) {
		(*env)->CallVoidMethod(env, pool, mid, a, b);
		if ((*env)->ExceptionCheck(env))
			(*env)->ExceptionClear(env);
	}
}

typedef struct {
	SoundPoolState *state;
	int sound_id;
} LoadNotify;

static void on_probe_prepared(GtkMediaStream *stream, GParamSpec *pspec, gpointer data)
{
	LoadNotify *notify = (LoadNotify *)data;
	JNIEnv *env = get_jni_env();
	int status = gtk_media_stream_get_error(stream) != NULL ? 1 : 0;

	call_pool_void2(env, notify->state->java_pool, "onLoadCompleteNative",
		notify->sound_id, status);
	g_free(notify);
}

typedef struct {
	SoundPoolState *state;
	int stream_id;
} PlayNotify;

static void on_play_ended(GtkMediaStream *stream, GParamSpec *pspec, gpointer data)
{
	PlayNotify *notify = (PlayNotify *)data;
	SoundPoolState *state = notify->state;
	JNIEnv *env = get_jni_env();

	if (notify->stream_id >= 1 && notify->stream_id <= (int)state->plays->len) {
		PlayEntry *entry = &g_array_index(state->plays, PlayEntry, notify->stream_id - 1);

		if (entry->stream == stream) {
			g_object_unref(stream);
			entry->stream = NULL;
		}
	}
	call_pool_void(env, state->java_pool, "onStreamEndedNative", notify->stream_id);
	g_free(notify);
}

JNIEXPORT jlong JNICALL Java_android_media_SoundPool_native_1constructor(JNIEnv *env, jobject this)
{
	SoundPoolState *state = g_new0(SoundPoolState, 1);

	state->sounds = g_array_new(FALSE, TRUE, sizeof(SoundEntry));
	state->plays = g_array_new(FALSE, TRUE, sizeof(PlayEntry));
	state->next_stream_id = 1;
	state->java_pool = _REF(this);
	return _INTPTR(state);
}

JNIEXPORT jint JNICALL Java_android_media_SoundPool_nativeLoad(JNIEnv *env, jclass class, jlong pool, jstring path)
{
	SoundPoolState *state = _PTR(pool);
	const char *native_path = (*env)->GetStringUTFChars(env, path, NULL);
	SoundEntry entry;
	GtkMediaStream *probe;
	LoadNotify *notify;
	int sound_id;

	if (!state || !native_path)
		return 0;
	entry.path = g_strdup(native_path);
	(*env)->ReleaseStringUTFChars(env, path, native_path);
	g_array_append_val(state->sounds, entry);
	sound_id = (int)state->sounds->len;
	probe = gtk_media_file_new_for_filename(entry.path);
	notify = g_new0(LoadNotify, 1);
	notify->state = state;
	notify->sound_id = sound_id;
	g_signal_connect_data(probe, "notify::prepared",
		G_CALLBACK(on_probe_prepared), notify, NULL, 0);
	/* The probe stream is released by the notify callback's
	 * caller chain keeping it alive until prepared fires;
	 * unref is deferred by holding via signal data: simplest
	 * correct-enough behaviour for short effect files is to
	 * keep the probe referenced until prepared, then drop. */
	g_signal_connect_data(probe, "notify::prepared",
		G_CALLBACK((GCallback)g_object_unref), NULL, NULL, 0);
	return sound_id;
}

static PlayEntry *find_play(SoundPoolState *state, jint stream_id)
{
	if (!state || stream_id < 1 || stream_id > (int)state->plays->len)
		return NULL;
	return &g_array_index(state->plays, PlayEntry, stream_id - 1);
}

JNIEXPORT jint JNICALL Java_android_media_SoundPool_nativePlay(JNIEnv *env, jclass class, jlong pool, jint sound_id, jfloat volume, jboolean looping)
{
	SoundPoolState *state = _PTR(pool);
	SoundEntry *entry;
	GtkMediaStream *stream;
	PlayEntry play;
	PlayNotify *notify;
	int stream_id;

	if (!state || sound_id < 1 || sound_id > (int)state->sounds->len)
		return 0;
	entry = &g_array_index(state->sounds, SoundEntry, sound_id - 1);
	if (!entry->path)
		return 0;
	stream = gtk_media_file_new_for_filename(entry->path);
	if (!stream)
		return 0;
	stream_id = state->next_stream_id++;
	while ((int)state->plays->len < stream_id) {
		PlayEntry empty = { NULL };
		g_array_append_val(state->plays, empty);
	}
	play.stream = stream;
	g_array_index(state->plays, PlayEntry, stream_id - 1) = play;
	notify = g_new0(PlayNotify, 1);
	notify->state = state;
	notify->stream_id = stream_id;
	g_signal_connect_data(stream, "notify::ended", G_CALLBACK(on_play_ended), notify, NULL, 0);
	gtk_media_stream_set_loop(stream, looping);
	gtk_media_stream_set_volume(stream, (gdouble)volume);
	gtk_media_stream_play(stream);
	return stream_id;
}

JNIEXPORT void JNICALL Java_android_media_SoundPool_nativePause(JNIEnv *env, jclass class, jlong pool, jint stream_id)
{
	PlayEntry *play = find_play(_PTR(pool), stream_id);

	if (play && play->stream)
		gtk_media_stream_pause(play->stream);
}

JNIEXPORT void JNICALL Java_android_media_SoundPool_nativeResume(JNIEnv *env, jclass class, jlong pool, jint stream_id)
{
	PlayEntry *play = find_play(_PTR(pool), stream_id);

	if (play && play->stream)
		gtk_media_stream_play(play->stream);
}

JNIEXPORT void JNICALL Java_android_media_SoundPool_nativeStop(JNIEnv *env, jclass class, jlong pool, jint stream_id)
{
	SoundPoolState *state = _PTR(pool);
	PlayEntry *play = find_play(state, stream_id);

	if (!play || !play->stream)
		return;
	gtk_media_stream_pause(play->stream);
	gtk_media_stream_seek(play->stream, 0);
	/* Keep the entry so a later resume plays from the top;
	 * Java removes it from its active map. */
	(void)state;
}

JNIEXPORT void JNICALL Java_android_media_SoundPool_nativeSetVolume(JNIEnv *env, jclass class, jlong pool, jint stream_id, jfloat volume)
{
	PlayEntry *play = find_play(_PTR(pool), stream_id);

	if (play && play->stream)
		gtk_media_stream_set_volume(play->stream, (gdouble)volume);
}

JNIEXPORT void JNICALL Java_android_media_SoundPool_nativeSetLooping(JNIEnv *env, jclass class, jlong pool, jint stream_id, jboolean looping)
{
	PlayEntry *play = find_play(_PTR(pool), stream_id);

	if (play && play->stream)
		gtk_media_stream_set_loop(play->stream, looping);
}

JNIEXPORT jboolean JNICALL Java_android_media_SoundPool_nativeUnload(JNIEnv *env, jclass class, jlong pool, jint sound_id)
{
	SoundPoolState *state = _PTR(pool);
	SoundEntry *entry;

	if (!state || sound_id < 1 || sound_id > (int)state->sounds->len)
		return FALSE;
	entry = &g_array_index(state->sounds, SoundEntry, sound_id - 1);
	if (!entry->path)
		return FALSE;
	g_free(entry->path);
	entry->path = NULL;
	return TRUE;
}

JNIEXPORT void JNICALL Java_android_media_SoundPool_nativeRelease(JNIEnv *env, jclass class, jlong pool)
{
	SoundPoolState *state = _PTR(pool);
	guint i;

	if (!state)
		return;
	for (i = 0; i < state->plays->len; i++) {
		PlayEntry *play = &g_array_index(state->plays, PlayEntry, i);

		if (play->stream) {
			gtk_media_stream_pause(play->stream);
			g_object_unref(play->stream);
			play->stream = NULL;
		}
	}
	for (i = 0; i < state->sounds->len; i++) {
		SoundEntry *entry = &g_array_index(state->sounds, SoundEntry, i);

		g_free(entry->path);
	}
	g_array_free(state->sounds, TRUE);
	g_array_free(state->plays, TRUE);
	if (state->java_pool)
		(*env)->DeleteGlobalRef(env, state->java_pool);
	g_free(state);
}
