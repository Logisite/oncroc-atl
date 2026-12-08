#include <math.h>
#include <dlfcn.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

#include <jni.h>

#include "../generated_headers/android_media_AudioManager.h"

/* libpulse is dlopen'd with a hand-declared ABI subset: the
 * host ships the runtime library without development
 * headers. Struct offsets below were calibrated against
 * the system libpulse (protocol 35) callback layouts:
 * server_info sample_spec rate at 36, default sink/source
 * names at 48/56; sink_info volume channels at 172, values
 * at 176, mute at 304 (channel map entries are int32 in
 * this build). */

typedef struct pa_mainloop_api pa_mainloop_api;
typedef struct pa_threaded_mainloop pa_threaded_mainloop;
typedef struct pa_context pa_context;
typedef struct pa_operation pa_operation;
typedef struct pa_simple pa_simple;

typedef void (*pa_context_notify_cb_t)(pa_context *c, void *userdata);
typedef void (*pa_server_info_cb_t)(pa_context *c, const void *info, void *userdata);
typedef void (*pa_sink_info_cb_t)(pa_context *c, const void *info, int eol, void *userdata);
typedef void (*pa_sink_input_info_cb_t)(pa_context *c, const void *info, int eol, void *userdata);
typedef void (*pa_context_success_cb_t)(pa_context *c, int success, void *userdata);

typedef struct { uint8_t channels; uint8_t pad[3]; uint32_t values[32]; } pa_cvolume_t;

static void *pulse_lib;
static void *pulse_simple_lib;
static pa_threaded_mainloop *ml;
static pa_context *ctx;

static pa_threaded_mainloop *(*p_ml_new)(void);
static const pa_mainloop_api *(*p_ml_api)(pa_threaded_mainloop *);
static int (*p_ml_start)(pa_threaded_mainloop *);
static void (*p_ml_free)(pa_threaded_mainloop *);
static void (*p_ml_lock)(pa_threaded_mainloop *);
static void (*p_ml_unlock)(pa_threaded_mainloop *);
static void (*p_ml_wait)(pa_threaded_mainloop *);
static void (*p_ml_signal)(pa_threaded_mainloop *);
static pa_context *(*p_ctx_new)(const pa_mainloop_api *, const char *);
static int (*p_ctx_connect)(pa_context *, const char *, int, pa_context_notify_cb_t);
static int (*p_ctx_get_state)(pa_context *);
static void (*p_ctx_unref)(pa_context *);
static pa_operation *(*p_get_server_info)(pa_context *, pa_server_info_cb_t, void *);
static pa_operation *(*p_get_sink_info)(pa_context *, const char *, pa_sink_info_cb_t, void *);
static pa_operation *(*p_get_sink_input_list)(pa_context *, pa_sink_input_info_cb_t, void *);
static pa_operation *(*p_set_sink_volume)(pa_context *, const char *, const pa_cvolume_t *, pa_context_success_cb_t, void *);
static pa_operation *(*p_set_sink_mute)(pa_context *, const char *, int, pa_context_success_cb_t, void *);
static pa_operation *(*p_set_source_mute)(pa_context *, const char *, int, pa_context_success_cb_t, void *);
static int (*p_op_state)(pa_operation *);
static void (*p_op_unref)(pa_operation *);

static pa_simple *(*p_simple_new)(const char *, const char *, int, const char *, const char *, const void *, void *, void *, int *);
static int (*p_simple_write)(pa_simple *, const void *, size_t, int *);
static int (*p_simple_drain)(pa_simple *, int *);
static void (*p_simple_free)(pa_simple *);

static void notify_cb(pa_context *c, void *userdata)
{
	(void)c;
	(void)userdata;
	if (ml)
		p_ml_signal(ml);
}

static void signal_op(void *userdata)
{
	(void)userdata;
	if (ml)
		p_ml_signal(ml);
}

static void wait_op(pa_operation *op)
{
	p_ml_signal(ml);
	while (p_op_state(op) == 0 /* PA_OPERATION_RUNNING */)
		p_ml_wait(ml);
	p_op_unref(op);
}

static int ensure_connected(void)
{
	if (ctx)
		return 1;
	if (!pulse_lib) {
		pulse_lib = dlopen("libpulse.so.0", RTLD_NOW | RTLD_GLOBAL);
		if (!pulse_lib)
			return 0;
		p_ml_new = (void *)dlsym(pulse_lib, "pa_threaded_mainloop_new");
		p_ml_api = (void *)dlsym(pulse_lib, "pa_threaded_mainloop_get_api");
		p_ml_start = (void *)dlsym(pulse_lib, "pa_threaded_mainloop_start");
		p_ml_free = (void *)dlsym(pulse_lib, "pa_threaded_mainloop_free");
		p_ml_lock = (void *)dlsym(pulse_lib, "pa_threaded_mainloop_lock");
		p_ml_unlock = (void *)dlsym(pulse_lib, "pa_threaded_mainloop_unlock");
		p_ml_wait = (void *)dlsym(pulse_lib, "pa_threaded_mainloop_wait");
		p_ml_signal = (void *)dlsym(pulse_lib, "pa_threaded_mainloop_signal");
		p_ctx_new = (void *)dlsym(pulse_lib, "pa_context_new");
		p_ctx_connect = (void *)dlsym(pulse_lib, "pa_context_connect");
		p_ctx_get_state = (void *)dlsym(pulse_lib, "pa_context_get_state");
		p_ctx_unref = (void *)dlsym(pulse_lib, "pa_context_unref");
		p_get_server_info = (void *)dlsym(pulse_lib, "pa_context_get_server_info");
		p_get_sink_info = (void *)dlsym(pulse_lib, "pa_context_get_sink_info_by_name");
		p_get_sink_input_list = (void *)dlsym(pulse_lib, "pa_context_get_sink_input_info_list");
		p_set_sink_volume = (void *)dlsym(pulse_lib, "pa_context_set_sink_volume_info_by_name");
		p_set_sink_mute = (void *)dlsym(pulse_lib, "pa_context_set_sink_mute_by_name");
		p_set_source_mute = (void *)dlsym(pulse_lib, "pa_context_set_source_mute_by_name");
		p_op_state = (void *)dlsym(pulse_lib, "pa_operation_get_state");
		p_op_unref = (void *)dlsym(pulse_lib, "pa_operation_unref");
		if (!p_ml_new || !p_ctx_new || !p_ctx_connect || !p_get_server_info)
			return 0;
	}
	ml = p_ml_new();
	if (!ml || p_ml_start(ml) < 0)
		return 0;
	ctx = p_ctx_new(p_ml_api(ml), "oncroc-atl-audiomanager");
	if (!ctx)
		return 0;
	p_ctx_connect(ctx, NULL, 0, notify_cb);
	for (int i = 0; i < 500; i++) {
		int state = p_ctx_get_state(ctx);

		if (state == 4 /* PA_CONTEXT_READY */)
			return 1;
		if (state == 0 /* PA_CONTEXT_FAILED */) {
			p_ctx_unref(ctx);
			ctx = NULL;
			return 0;
		}
		usleep(10000);
	}
	p_ctx_unref(ctx);
	ctx = NULL;
	return 0;
}

typedef struct {
	char *sink_name;
	char *source_name;
	uint32_t rate;
	int done;
} ServerInfoResult;

static void server_info_cb(pa_context *c, const void *info, void *userdata)
{
	ServerInfoResult *result = (ServerInfoResult *)userdata;
	const char *const *words = (const char *const *)info;
	const uint32_t *u32s = (const uint32_t *)info;

	(void)c;
	if (info) {
		result->sink_name = words[6] ? strdup(words[6]) : NULL;
		result->source_name = words[7] ? strdup(words[7]) : NULL;
		result->rate = u32s[9];
	}
	if (ml)
		p_ml_signal(ml);
}

typedef struct {
	int channels;
	uint32_t volume_sum;
	int mute;
	int found;
} SinkInfoResult;

static void sink_info_cb(pa_context *c, const void *info, int eol, void *userdata)
{
	SinkInfoResult *result = (SinkInfoResult *)userdata;
	const uint8_t *bytes = (const uint8_t *)info;

	(void)c;
	if (!eol && info) {
		uint32_t sum = 0;
		int channels = bytes[172];

		if (channels < 1 || channels > 32)
			channels = 2;
		for (int i = 0; i < channels; i++) {
			uint32_t value;
			memcpy(&value, bytes + 176 + i * 4, 4);
			sum += value;
		}
		result->channels = channels;
		result->volume_sum = sum;
		memcpy(&result->mute, bytes + 304, 4);
		result->found = 1;
	}
	if (ml)
		p_ml_signal(ml);
}

static void count_input_cb(pa_context *c, const void *info, int eol, void *userdata)
{
	int *count = (int *)userdata;

	(void)c;
	(void)info;
	if (!eol)
		(*count)++;
	else if (ml)
		p_ml_signal(ml);
}

JNIEXPORT jboolean JNICALL Java_android_media_AudioManager_nativeAvailable(JNIEnv *env, jclass class)
{
	return ensure_connected() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jobjectArray JNICALL Java_android_media_AudioManager_nativeGetServerInfo(JNIEnv *env, jclass class)
{
	ServerInfoResult result;
	jobjectArray out;
	jstring sink, source;
	char rate_buf[16];

	if (!ensure_connected())
		return NULL;
	memset(&result, 0, sizeof(result));
	p_ml_lock(ml);
	wait_op(p_get_server_info(ctx, server_info_cb, &result));
	p_ml_unlock(ml);
	if (!result.done)
		return NULL;
	sink = (*env)->NewStringUTF(env, result.sink_name ? result.sink_name : "");
	source = (*env)->NewStringUTF(env, result.source_name ? result.source_name : "");
	snprintf(rate_buf, sizeof(rate_buf), "%u", result.rate);
	out = (*env)->NewObjectArray(env, 3,
		(*env)->FindClass(env, "java/lang/String"), NULL);
	(*env)->SetObjectArrayElement(env, out, 0, sink);
	(*env)->SetObjectArrayElement(env, out, 1, source);
	(*env)->SetObjectArrayElement(env, out, 2, (*env)->NewStringUTF(env, rate_buf));
	free(result.sink_name);
	free(result.source_name);
	return out;
}

JNIEXPORT jint JNICALL Java_android_media_AudioManager_nativeGetSinkVolumePercent(JNIEnv *env, jclass class)
{
	SinkInfoResult result;

	if (!ensure_connected())
		return -1;
	memset(&result, 0, sizeof(result));
	p_ml_lock(ml);
	wait_op(p_get_sink_info(ctx, NULL, sink_info_cb, &result));
	p_ml_unlock(ml);
	if (!result.found || result.channels <= 0)
		return -1;
	return (jint)(((uint64_t)result.volume_sum / result.channels) * 100 / 65536);
}

JNIEXPORT jint JNICALL Java_android_media_AudioManager_nativeGetSinkMuted(JNIEnv *env, jclass class)
{
	SinkInfoResult result;

	if (!ensure_connected())
		return -1;
	memset(&result, 0, sizeof(result));
	p_ml_lock(ml);
	wait_op(p_get_sink_info(ctx, NULL, sink_info_cb, &result));
	p_ml_unlock(ml);
	return result.found ? result.mute : -1;
}

JNIEXPORT void JNICALL Java_android_media_AudioManager_nativeSetSinkVolumePercent(JNIEnv *env, jclass class, jint percent)
{
	SinkInfoResult info;
	pa_cvolume_t volume;

	if (!ensure_connected())
		return;
	memset(&info, 0, sizeof(info));
	p_ml_lock(ml);
	wait_op(p_get_sink_info(ctx, NULL, sink_info_cb, &info));
	memset(&volume, 0, sizeof(volume));
	volume.channels = (uint8_t)(info.channels >= 1 && info.channels <= 32 ? info.channels : 2);
	for (int i = 0; i < volume.channels; i++)
		volume.values[i] = (uint32_t)((percent < 0 ? 0 : percent) * 65536 / 100);
	wait_op(p_set_sink_volume(ctx, NULL, &volume, (pa_context_success_cb_t)signal_op, NULL));
	p_ml_unlock(ml);
}

JNIEXPORT void JNICALL Java_android_media_AudioManager_nativeSetSinkMuted(JNIEnv *env, jclass class, jboolean muted)
{
	if (!ensure_connected())
		return;
	p_ml_lock(ml);
	wait_op(p_set_sink_mute(ctx, NULL, muted ? 1 : 0, (pa_context_success_cb_t)signal_op, NULL));
	p_ml_unlock(ml);
}

JNIEXPORT void JNICALL Java_android_media_AudioManager_nativeSetSourceMuted(JNIEnv *env, jclass class, jboolean muted)
{
	if (!ensure_connected())
		return;
	p_ml_lock(ml);
	wait_op(p_set_source_mute(ctx, NULL, muted ? 1 : 0, (pa_context_success_cb_t)signal_op, NULL));
	p_ml_unlock(ml);
}

JNIEXPORT jboolean JNICALL Java_android_media_AudioManager_nativeAnySinkInput(JNIEnv *env, jclass class)
{
	int count = 0;

	if (!ensure_connected())
		return JNI_FALSE;
	p_ml_lock(ml);
	wait_op(p_get_sink_input_list(ctx, count_input_cb, &count));
	p_ml_unlock(ml);
	return count > 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL Java_android_media_AudioManager_nativePlayTone(JNIEnv *env, jclass class, jint freq_hz, jint duration_ms)
{
	typedef struct { uint8_t format; uint32_t rate; uint8_t channels; uint8_t pad[3]; } spec_t;
	pa_simple *simple;
	spec_t spec;
	int error = 0;
	int frames;
	int16_t *buffer;
	double phase_step;
	double phase = 0;
	size_t bytes;

	if (!pulse_simple_lib) {
		pulse_simple_lib = dlopen("libpulse-simple.so.0", RTLD_NOW | RTLD_GLOBAL);
		if (!pulse_simple_lib)
			return;
		p_simple_new = (void *)dlsym(pulse_simple_lib, "pa_simple_new");
		p_simple_write = (void *)dlsym(pulse_simple_lib, "pa_simple_write");
		p_simple_drain = (void *)dlsym(pulse_simple_lib, "pa_simple_drain");
		p_simple_free = (void *)dlsym(pulse_simple_lib, "pa_simple_free");
		if (!p_simple_new || !p_simple_write)
			return;
	}
	memset(&spec, 0, sizeof(spec));
	spec.format = 1; /* PA_SAMPLE_S16LE */
	spec.rate = 44100;
	spec.channels = 1;
	simple = p_simple_new(NULL, "oncroc-atl", 0 /* PA_STREAM_PLAYBACK */, NULL,
		"ATL sound effect", &spec, NULL, NULL, &error);
	if (!simple)
		return;
	frames = 44100 * duration_ms / 1000;
	if (frames < 1)
		frames = 1;
	buffer = (int16_t *)malloc((size_t)frames * sizeof(int16_t));
	if (!buffer) {
		p_simple_free(simple);
		return;
	}
	phase_step = 2.0 * 3.141592653589793 * freq_hz / 44100.0;
	for (int i = 0; i < frames; i++) {
		double fade = 1.0;
		int envelope = duration_ms > 20 ? 441 : frames / 10;

		if (i < envelope)
			fade = (double)i / envelope;
		else if (frames - i < envelope)
			fade = (double)(frames - i) / envelope;
		buffer[i] = (int16_t)(16000 * fade * sin(phase));
		phase += phase_step;
	}
	bytes = (size_t)frames * sizeof(int16_t);
	p_simple_write(simple, buffer, bytes, &error);
	if (p_simple_drain)
		p_simple_drain(simple, &error);
	free(buffer);
	p_simple_free(simple);
}
