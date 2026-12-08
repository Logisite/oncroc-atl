#include <alsa/asoundlib.h>
#include <math.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "../defines.h"
#include "../util.h"
#include "audio.h"

#include "../generated_headers/android_media_AudioTrack.h"

/* AudioTrack over the ALSA default playback device. The
 * Java layer owns the transport state machine (play state,
 * static buffering, position accounting); this layer owns
 * the PCM handle and translates commands. Volume scaling
 * happens on a private copy so caller buffers are never
 * mutated. */

#define ATL_ERROR_BAD_VALUE (-2)
#define ATL_ERROR_INVALID_OPERATION (-3)

#define ENCODING_PCM_16BIT 2
#define ENCODING_PCM_8BIT 3
#define ENCODING_PCM_FLOAT 4

#define PERFORMANCE_MODE_LOW_LATENCY 1

typedef struct {
	JavaVM *jvm;
	jobject track;
	snd_pcm_t *pcm;
	snd_async_handler_t *handler;
	jmethodID period_mid;
} CallbackData;

static int encoding_bytes_per_sample(jint encoding)
{
	switch (encoding) {
	case ENCODING_PCM_FLOAT:
		return 4;
	case ENCODING_PCM_8BIT:
		return 1;
	default:
		return 2;
	}
}

static snd_pcm_format_t alsa_format_for_encoding(jint encoding)
{
	switch (encoding) {
	case ENCODING_PCM_FLOAT:
		return SND_PCM_FORMAT_FLOAT_LE;
	case ENCODING_PCM_8BIT:
		return SND_PCM_FORMAT_U8;
	default:
		return SND_PCM_FORMAT_S16_LE;
	}
}

static void bump_underruns(JNIEnv *env, jobject this)
{
	jint underruns = _GET_INT_FIELD(this, "underrunCount");

	_SET_INT_FIELD(this, "underrunCount", underruns + 1);
}

static void periodic_callback(snd_async_handler_t *handler)
{
	CallbackData *data = snd_async_handler_get_callback_private(handler);
	JNIEnv *env = NULL;
	jint attach_result = JNI_ERR;
	snd_pcm_sframes_t delay = 0;

	if ((*data->jvm)->GetEnv(data->jvm, (void **)&env, JNI_VERSION_1_6) == JNI_EDETACHED)
		attach_result = (*data->jvm)->AttachCurrentThread(data->jvm, (void **)&env, NULL);
	if (!env)
		return;
	if (snd_pcm_state(data->pcm) == SND_PCM_STATE_XRUN) {
		snd_pcm_recover(data->pcm, -EPIPE, 0);
		bump_underruns(env, data->track);
	}
	if (snd_pcm_delay(data->pcm, &delay) < 0)
		delay = 0;
	if (data->period_mid) {
		(*env)->CallVoidMethod(env, data->track, data->period_mid, (jint)delay);
		if ((*env)->ExceptionCheck(env))
			(*env)->ExceptionClear(env);
	}
	if (attach_result == JNI_OK)
		(*data->jvm)->DetachCurrentThread(data->jvm);
}

static int set_start_threshold(snd_pcm_t *pcm, snd_pcm_uframes_t threshold)
{
	snd_pcm_sw_params_t *sw_params;
	int ret;

	snd_pcm_sw_params_malloc(&sw_params);
	ret = snd_pcm_sw_params_current(pcm, sw_params);
	if (ret == 0)
		ret = snd_pcm_sw_params_set_start_threshold(pcm, sw_params, threshold);
	if (ret == 0)
		ret = snd_pcm_sw_params(pcm, sw_params);
	snd_pcm_sw_params_free(sw_params);
	return ret;
}

JNIEXPORT jboolean JNICALL Java_android_media_AudioTrack_native_1constructor(JNIEnv *env, jobject this, jint streamType, jint rate, jint channel_config, jint encoding, jint buffer_size, jint mode, jint performance_mode)
{
	snd_pcm_t *pcm_handle = NULL;
	snd_pcm_hw_params_t *params = NULL;
	unsigned int channels = 0;
	unsigned int channels_out = 0;
	unsigned int period_time = 0;
	unsigned int buffer_time = 0;
	unsigned int actual_rate = 0;
	snd_pcm_uframes_t buffer_frames;
	snd_pcm_uframes_t period_size = 0;
	int bytes_per_sample = encoding_bytes_per_sample(encoding);
	int ret;

	(void)streamType;
	(void)mode;

	ret = snd_pcm_open(&pcm_handle, PCM_DEVICE, SND_PCM_STREAM_PLAYBACK, 0);
	if (ret < 0) {
		printf("AudioTrack: cannot open PCM device: %s\n", snd_strerror(ret));
		return JNI_FALSE;
	}
	snd_pcm_hw_params_malloc(&params);
	helper_hw_params_init(pcm_handle, params, (unsigned int)rate, channel_config,
		alsa_format_for_encoding(encoding), &channels);
	if (channels < 1)
		channels = 1;
	buffer_frames = (snd_pcm_uframes_t)(buffer_size / (int)channels / bytes_per_sample);
	if (buffer_frames < 1)
		buffer_frames = 1;
	ret = snd_pcm_hw_params_set_buffer_size_near(pcm_handle, params, &buffer_frames);
	if (ret < 0)
		printf("AudioTrack: cannot set buffer size: %s\n", snd_strerror(ret));
	ret = snd_pcm_hw_params_get_buffer_time(params, &buffer_time, NULL);
	if (ret == 0 && buffer_time > 0) {
		period_time = buffer_time / (performance_mode == PERFORMANCE_MODE_LOW_LATENCY ? 8 : 4);
		if (period_time < 1)
			period_time = 1;
		snd_pcm_hw_params_set_period_time_near(pcm_handle, params, &period_time, NULL);
	}
	ret = snd_pcm_hw_params(pcm_handle, params);
	if (ret < 0) {
		printf("AudioTrack: cannot set hardware parameters: %s\n", snd_strerror(ret));
		snd_pcm_hw_params_free(params);
		snd_pcm_close(pcm_handle);
		_SET_LONG_FIELD(this, "pcm_handle", 0);
		return JNI_FALSE;
	}
	snd_pcm_hw_params_get_channels(params, &channels_out);
	snd_pcm_hw_params_get_rate(params, &actual_rate, 0);
	snd_pcm_hw_params_get_period_size(params, &period_size, 0);
	snd_pcm_hw_params_get_period_time(params, &period_time, NULL);
	ret = set_start_threshold(pcm_handle, period_size > 0 ? period_size : 1);
	if (ret < 0)
		printf("AudioTrack: cannot set start threshold: %s\n", snd_strerror(ret));

	printf("AudioTrack: PCM %s rate=%u channels=%u period_us=%u\n",
		snd_pcm_name(pcm_handle), actual_rate, channels_out, period_time);

	_SET_LONG_FIELD(this, "pcm_handle", _INTPTR(pcm_handle));
	_SET_LONG_FIELD(this, "params", _INTPTR(params));
	_SET_INT_FIELD(this, "channels", (jint)channels_out);
	_SET_INT_FIELD(this, "period_time", (jint)period_time);
	_SET_INT_FIELD(this, "startThresholdInFrames", (jint)period_size);
	return JNI_TRUE;
}

static jint map_write_error(int ret)
{
	return ret == -EINVAL ? ATL_ERROR_BAD_VALUE : ATL_ERROR_INVALID_OPERATION;
}

static void scale_copy(void *buffer, int frames, int frame_bytes, jint encoding, float volume)
{
	if (volume == 1.0f)
		return;
	if (encoding == ENCODING_PCM_FLOAT) {
		float *samples = (float *)buffer;
		int samples_count = frames * frame_bytes / 4;
		int i;

		for (i = 0; i < samples_count; i++) {
			double value = (double)samples[i] * (double)volume;

			if (value > 1.0)
				value = 1.0;
			else if (value < -1.0)
				value = -1.0;
			samples[i] = (float)value;
		}
	} else if (encoding == ENCODING_PCM_8BIT) {
		uint8_t *samples = (uint8_t *)buffer;
		int samples_count = frames * frame_bytes;
		int i;

		for (i = 0; i < samples_count; i++) {
			int value = 128 + (int)lrint(((int)samples[i] - 128) * (double)volume);

			if (value < 0)
				value = 0;
			else if (value > 255)
				value = 255;
			samples[i] = (uint8_t)value;
		}
	} else {
		int16_t *samples = (int16_t *)buffer;
		int samples_count = frames * frame_bytes / 2;
		int i;

		for (i = 0; i < samples_count; i++) {
			long value = lrint((double)samples[i] * (double)volume);

			if (value > 32767)
				value = 32767;
			else if (value < -32768)
				value = -32768;
			samples[i] = (int16_t)value;
		}
	}
}

static jint write_scaled(JNIEnv *env, jobject this, snd_pcm_t *pcm, void *copy,
	int frames, int frame_bytes, jint encoding, float volume, int blocking)
{
	int done = 0;

	scale_copy(copy, frames, frame_bytes, encoding, volume);
	while (done < frames) {
		snd_pcm_sframes_t written = snd_pcm_writei(pcm,
			(char *)copy + (size_t)done * (size_t)frame_bytes, (snd_pcm_uframes_t)(frames - done));

		if (written == -EPIPE) {
			bump_underruns(env, this);
			snd_pcm_recover(pcm, (int)written, 0);
			continue;
		}
		if (written < 0) {
			if ((int)written == -EAGAIN && blocking) {
				snd_pcm_wait(pcm, 250);
				continue;
			}
			return done > 0 ? done : map_write_error((int)written);
		}
		if (written == 0) {
			if (blocking) {
				snd_pcm_wait(pcm, 250);
				continue;
			}
			break;
		}
		done += (int)written;
		if (!blocking)
			break;
	}
	return done;
}

static int track_frame_bytes(JNIEnv *env, jobject this, jint encoding)
{
	jint channels = _GET_INT_FIELD(this, "channels");

	if (channels < 1)
		channels = 1;
	return (int)channels * encoding_bytes_per_sample(encoding);
}

JNIEXPORT jint JNICALL Java_android_media_AudioTrack_native_1write___3BIIFZ(JNIEnv *env, jobject this, jbyteArray audio_data, jint offset_in_bytes, jint frames_to_write, jfloat volume, jboolean blocking)
{
	snd_pcm_t *pcm = _PTR(_GET_LONG_FIELD(this, "pcm_handle"));
	jint encoding = _GET_INT_FIELD(this, "audioFormat");
	int frame_bytes = track_frame_bytes(env, this, encoding);
	int total_bytes = (int)frames_to_write * frame_bytes;
	void *copy;
	jint result;

	if (!pcm)
		return ATL_ERROR_INVALID_OPERATION;
	if (frames_to_write < 0 || offset_in_bytes < 0)
		return ATL_ERROR_BAD_VALUE;
	if (frames_to_write == 0)
		return 0;
	copy = malloc((size_t)total_bytes);
	if (!copy)
		return ATL_ERROR_INVALID_OPERATION;
	(*env)->GetByteArrayRegion(env, audio_data, offset_in_bytes, total_bytes, copy);
	if ((*env)->ExceptionCheck(env)) {
		(*env)->ExceptionClear(env);
		free(copy);
		return ATL_ERROR_BAD_VALUE;
	}
	result = write_scaled(env, this, pcm, copy, (int)frames_to_write, frame_bytes,
		encoding, volume, blocking);
	free(copy);
	return result;
}

JNIEXPORT jint JNICALL Java_android_media_AudioTrack_native_1write___3SIIFZ(JNIEnv *env, jobject this, jshortArray audio_data, jint offset_in_shorts, jint frames_to_write, jfloat volume, jboolean blocking)
{
	snd_pcm_t *pcm = _PTR(_GET_LONG_FIELD(this, "pcm_handle"));
	jint encoding = _GET_INT_FIELD(this, "audioFormat");
	int frame_bytes = track_frame_bytes(env, this, encoding);
	int total_shorts = (int)frames_to_write * (frame_bytes / 2);
	void *copy;
	jint result;

	if (!pcm)
		return ATL_ERROR_INVALID_OPERATION;
	if (frames_to_write < 0 || offset_in_shorts < 0)
		return ATL_ERROR_BAD_VALUE;
	if (frames_to_write == 0)
		return 0;
	copy = malloc((size_t)total_shorts * sizeof(jshort));
	if (!copy)
		return ATL_ERROR_INVALID_OPERATION;
	(*env)->GetShortArrayRegion(env, audio_data, offset_in_shorts, total_shorts, (jshort *)copy);
	if ((*env)->ExceptionCheck(env)) {
		(*env)->ExceptionClear(env);
		free(copy);
		return ATL_ERROR_BAD_VALUE;
	}
	result = write_scaled(env, this, pcm, copy, (int)frames_to_write, frame_bytes,
		encoding, volume, blocking);
	free(copy);
	return result;
}

JNIEXPORT jint JNICALL Java_android_media_AudioTrack_native_1write___3FIIFZ(JNIEnv *env, jobject this, jfloatArray audio_data, jint offset_in_floats, jint frames_to_write, jfloat volume, jboolean blocking)
{
	snd_pcm_t *pcm = _PTR(_GET_LONG_FIELD(this, "pcm_handle"));
	jint encoding = _GET_INT_FIELD(this, "audioFormat");
	int frame_bytes = track_frame_bytes(env, this, encoding);
	int total_floats = (int)frames_to_write * (frame_bytes / 4);
	void *copy;
	jint result;

	if (!pcm)
		return ATL_ERROR_INVALID_OPERATION;
	if (frames_to_write < 0 || offset_in_floats < 0)
		return ATL_ERROR_BAD_VALUE;
	if (frames_to_write == 0)
		return 0;
	copy = malloc((size_t)total_floats * sizeof(jfloat));
	if (!copy)
		return ATL_ERROR_INVALID_OPERATION;
	(*env)->GetFloatArrayRegion(env, audio_data, offset_in_floats, total_floats, (jfloat *)copy);
	if ((*env)->ExceptionCheck(env)) {
		(*env)->ExceptionClear(env);
		free(copy);
		return ATL_ERROR_BAD_VALUE;
	}
	result = write_scaled(env, this, pcm, copy, (int)frames_to_write, frame_bytes,
		encoding, volume, blocking);
	free(copy);
	return result;
}

JNIEXPORT void JNICALL Java_android_media_AudioTrack_native_1play(JNIEnv *env, jobject this, jboolean low_start_threshold)
{
	snd_pcm_t *pcm = _PTR(_GET_LONG_FIELD(this, "pcm_handle"));
	snd_pcm_state_t pcm_state;

	if (!pcm)
		return;
	if (!_GET_BOOL_FIELD(this, "periodCallbackRegistered")) {
		CallbackData *data = (CallbackData *)calloc(1, sizeof(CallbackData));
		jclass cls = _CLASS(this);

		(*env)->GetJavaVM(env, &data->jvm);
		data->track = _REF(this);
		data->pcm = pcm;
		data->period_mid = (*env)->GetMethodID(env, cls, "onPeriodElapsedNative", "(I)V");
		if ((*env)->ExceptionCheck(env))
			(*env)->ExceptionClear(env);
		if (data->period_mid
				&& snd_async_add_pcm_handler(&data->handler, pcm, periodic_callback, data) == 0) {
			_SET_LONG_FIELD(this, "callback_data", _INTPTR(data));
			_SET_BOOL_FIELD(this, "periodCallbackRegistered", JNI_TRUE);
		} else {
			(*env)->DeleteGlobalRef(env, data->track);
			free(data);
		}
	}
	if (low_start_threshold)
		set_start_threshold(pcm, 1);
	pcm_state = snd_pcm_state(pcm);
	if (pcm_state == SND_PCM_STATE_PAUSED)
		snd_pcm_pause(pcm, 0);
	else if (pcm_state == SND_PCM_STATE_PREPARED)
		snd_pcm_start(pcm);
}

JNIEXPORT void JNICALL Java_android_media_AudioTrack_native_1setPaused(JNIEnv *env, jobject this, jboolean paused)
{
	snd_pcm_t *pcm = _PTR(_GET_LONG_FIELD(this, "pcm_handle"));

	(void)env;
	if (pcm)
		snd_pcm_pause(pcm, paused ? 1 : 0);
}

JNIEXPORT jboolean JNICALL Java_android_media_AudioTrack_native_1stopPrepare(JNIEnv *env, jobject this)
{
	snd_pcm_t *pcm = _PTR(_GET_LONG_FIELD(this, "pcm_handle"));

	(void)env;
	if (!pcm)
		return JNI_FALSE;
	snd_pcm_drop(pcm);
	return snd_pcm_prepare(pcm) == 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jboolean JNICALL Java_android_media_AudioTrack_native_1release(JNIEnv *env, jobject this)
{
	snd_pcm_t *pcm = _PTR(_GET_LONG_FIELD(this, "pcm_handle"));
	snd_pcm_hw_params_t *params = _PTR(_GET_LONG_FIELD(this, "params"));
	CallbackData *data = _PTR(_GET_LONG_FIELD(this, "callback_data"));

	if (data) {
		if (data->handler)
			snd_async_del_handler(data->handler);
		if (data->track)
			(*env)->DeleteGlobalRef(env, data->track);
		free(data);
		_SET_LONG_FIELD(this, "callback_data", 0);
		_SET_BOOL_FIELD(this, "periodCallbackRegistered", JNI_FALSE);
	}
	if (params) {
		snd_pcm_hw_params_free(params);
		_SET_LONG_FIELD(this, "params", 0);
	}
	if (pcm) {
		snd_pcm_close(pcm);
		_SET_LONG_FIELD(this, "pcm_handle", 0);
	}
	return JNI_TRUE;
}

JNIEXPORT jint JNICALL Java_android_media_AudioTrack_native_1getDelayFrames(JNIEnv *env, jobject this)
{
	snd_pcm_t *pcm = _PTR(_GET_LONG_FIELD(this, "pcm_handle"));
	snd_pcm_sframes_t delay = 0;

	(void)env;
	if (!pcm)
		return -1;
	if (snd_pcm_delay(pcm, &delay) < 0)
		return -1;
	return (jint)delay;
}

JNIEXPORT jlong JNICALL Java_android_media_AudioTrack_native_1getTimestampNano(JNIEnv *env, jobject this)
{
	snd_pcm_t *pcm = _PTR(_GET_LONG_FIELD(this, "pcm_handle"));
	snd_htimestamp_t timestamp;
	snd_pcm_uframes_t avail = 0;

	(void)env;
	if (!pcm)
		return -1;
	if (snd_pcm_htimestamp(pcm, &avail, &timestamp) < 0)
		return -1;
	return (jlong)timestamp.tv_sec * 1000000000LL + (jlong)timestamp.tv_nsec;
}

JNIEXPORT jboolean JNICALL Java_android_media_AudioTrack_native_1setStartThreshold(JNIEnv *env, jobject this, jint threshold)
{
	snd_pcm_t *pcm = _PTR(_GET_LONG_FIELD(this, "pcm_handle"));

	(void)env;
	if (!pcm || threshold < 0)
		return JNI_FALSE;
	return set_start_threshold(pcm, (snd_pcm_uframes_t)threshold) == 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL Java_android_media_AudioTrack_native_1getMinBufferSize(JNIEnv *env, jclass this_class, jint sample_rate, jint channel_config, jint encoding)
{
	snd_pcm_t *pcm_handle = NULL;
	snd_pcm_hw_params_t *params = NULL;
	unsigned int channels = 0;
	snd_pcm_uframes_t period_size = 0;
	int ret;

	(void)env;
	(void)this_class;
	ret = snd_pcm_open(&pcm_handle, PCM_DEVICE, SND_PCM_STREAM_PLAYBACK, 0);
	if (ret < 0)
		return ATL_ERROR_BAD_VALUE;
	snd_pcm_hw_params_malloc(&params);
	helper_hw_params_init(pcm_handle, params, (unsigned int)sample_rate, channel_config,
		alsa_format_for_encoding(encoding), &channels);
	ret = snd_pcm_hw_params(pcm_handle, params);
	if (ret == 0)
		ret = snd_pcm_hw_params_get_period_size(params, &period_size, 0);
	snd_pcm_hw_params_free(params);
	snd_pcm_close(pcm_handle);
	if (ret < 0 || period_size == 0 || channels < 1)
		return ATL_ERROR_BAD_VALUE;
	return (jint)(period_size * channels * (snd_pcm_uframes_t)encoding_bytes_per_sample(encoding));
}

JNIEXPORT jint JNICALL Java_android_media_AudioTrack_native_1getNativeOutputSampleRate(JNIEnv *env, jclass this_class, jint stream_type)
{
	snd_pcm_t *pcm_handle = NULL;
	snd_pcm_hw_params_t *params = NULL;
	unsigned int channels = 0;
	unsigned int rate = 0;
	int ret;

	(void)env;
	(void)this_class;
	(void)stream_type;
	ret = snd_pcm_open(&pcm_handle, PCM_DEVICE, SND_PCM_STREAM_PLAYBACK, 0);
	if (ret < 0)
		return -1;
	snd_pcm_hw_params_malloc(&params);
	helper_hw_params_init(pcm_handle, params, 44100, 12, SND_PCM_FORMAT_S16_LE, &channels);
	ret = snd_pcm_hw_params(pcm_handle, params);
	if (ret == 0)
		snd_pcm_hw_params_get_rate(params, &rate, 0);
	snd_pcm_hw_params_free(params);
	snd_pcm_close(pcm_handle);
	return ret == 0 ? (jint)rate : -1;
}
