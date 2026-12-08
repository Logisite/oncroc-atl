#include <stdint.h>
#include <errno.h>
#include <fcntl.h>
#include <jni.h>
#include <linux/videodev2.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <unistd.h>

#include "../generated_headers/android_hardware_camera2_CameraManager.h"

static int open_video_node(int index, int flags)
{
	char path[32];

	snprintf(path, sizeof(path), "/dev/video%d", index);
	return open(path, flags | O_NONBLOCK | O_CLOEXEC);
}

/* Enumerate /dev/videoN nodes that report video capture
 * capability. Ids are the node suffixes, stable per boot. */
JNIEXPORT jobjectArray JNICALL Java_android_hardware_camera2_CameraManager_nativeEnumerateCameras(JNIEnv *env, jclass class)
{
	jclass string_class = (*env)->FindClass(env, "java/lang/String");
	jobjectArray result = NULL;
	int ids[64];
	int count = 0;
	int i;

	for (i = 0; i < 64 && count < 64; i++) {
		int fd = open_video_node(i, O_RDWR);
		struct v4l2_capability cap;

		if (fd < 0)
			continue;
		if (ioctl(fd, VIDIOC_QUERYCAP, &cap) == 0) {
			unsigned caps = cap.capabilities & V4L2_CAP_DEVICE_CAPS
				? cap.device_caps : cap.capabilities;

			if (caps & V4L2_CAP_VIDEO_CAPTURE)
				ids[count++] = i;
		}
		close(fd);
	}
	result = (*env)->NewObjectArray(env, count, string_class, NULL);
	for (i = 0; i < count; i++) {
		char buf[16];
		jstring value;

		snprintf(buf, sizeof(buf), "%d", ids[i]);
		value = (*env)->NewStringUTF(env, buf);
		(*env)->SetObjectArrayElement(env, result, i, value);
	}
	return result;
}

/* Packed result: [formatCount, fourcc, maxWidth, maxHeight, ...]
 * with the largest discrete frame size per enumerated pixel
 * format (capped). Empty array (count 0) when the device
 * cannot be opened or reports nothing. */
JNIEXPORT jintArray JNICALL Java_android_hardware_camera2_CameraManager_nativeCameraInfo(JNIEnv *env, jclass class, jstring id_jstring)
{
	const char *id = (*env)->GetStringUTFChars(env, id_jstring, NULL);
	int index = id ? atoi(id) : -1;
	int fd = index >= 0 ? open_video_node(index, O_RDWR) : -1;
	int packed[3 + 16 * 3];
	int count = 0;
	struct v4l2_fmtdesc fmtdesc;

	packed[0] = 0;
	packed[1] = 0;
	packed[2] = 0;
	if (fd >= 0) {
		memset(&fmtdesc, 0, sizeof(fmtdesc));
		fmtdesc.type = V4L2_BUF_TYPE_VIDEO_CAPTURE;
		for (fmtdesc.index = 0;
		     fmtdesc.index < 16 && ioctl(fd, VIDIOC_ENUM_FMT, &fmtdesc) == 0;
		     fmtdesc.index++) {
			struct v4l2_frmsizeenum frmsize;
			int max_w = 0, max_h = 0;

			memset(&frmsize, 0, sizeof(frmsize));
			frmsize.pixel_format = fmtdesc.pixelformat;
			for (frmsize.index = 0;
			     frmsize.index < 64 && ioctl(fd, VIDIOC_ENUM_FRAMESIZES, &frmsize) == 0;
			     frmsize.index++) {
				if (frmsize.type == V4L2_FRMSIZE_TYPE_DISCRETE) {
					if ((int)frmsize.discrete.width > max_w)
						max_w = frmsize.discrete.width;
					if ((int)frmsize.discrete.height > max_h)
						max_h = frmsize.discrete.height;
				} else if (frmsize.type == V4L2_FRMSIZE_TYPE_STEPWISE) {
					max_w = (int)frmsize.stepwise.max_width;
					max_h = (int)frmsize.stepwise.max_height;
					break;
				}
			}
			if (max_w > 0 && max_h > 0) {
				packed[3 + count * 3] = (int)fmtdesc.pixelformat;
				packed[3 + count * 3 + 1] = max_w;
				packed[3 + count * 3 + 2] = max_h;
				count++;
			}
		}
		close(fd);
	}
	packed[0] = count;
	if (id)
		(*env)->ReleaseStringUTFChars(env, id_jstring, id);
	jintArray result = (*env)->NewIntArray(env, 3 + count * 3);

	if (result)
		(*env)->SetIntArrayRegion(env, result, 0, 3 + count * 3, packed);
	return result;
}

JNIEXPORT jint JNICALL Java_android_hardware_camera2_CameraManager_nativeOpenCamera(JNIEnv *env, jclass class, jstring id_jstring)
{
	const char *id = (*env)->GetStringUTFChars(env, id_jstring, NULL);
	int index = id ? atoi(id) : -1;
	int fd = index >= 0 ? open_video_node(index, O_RDWR) : -1;
	int saved_errno = errno;

	if (id)
		(*env)->ReleaseStringUTFChars(env, id_jstring, id);
	return fd >= 0 ? fd : -saved_errno;
}

JNIEXPORT void JNICALL Java_android_hardware_camera2_CameraManager_nativeCloseCamera(JNIEnv *env, jclass class, jint fd)
{
	if (fd >= 0)
		close(fd);
}

#include <poll.h>
#include <sys/mman.h>

typedef struct {
	int fd;
	int active;
	int nbufs;
	void *mem[8];
	size_t len[8];
	uint32_t fourcc;
	int width;
	int height;
} AtlStreamSlot;

#define ATL_STREAM_SLOTS 8
static AtlStreamSlot atl_streams[ATL_STREAM_SLOTS];

static AtlStreamSlot *atl_find_slot(int fd, int create)
{
	int i;

	for (i = 0; i < ATL_STREAM_SLOTS; i++)
		if (atl_streams[i].active && atl_streams[i].fd == fd)
			return &atl_streams[i];
	if (!create)
		return NULL;
	for (i = 0; i < ATL_STREAM_SLOTS; i++)
		if (!atl_streams[i].active) {
			memset(&atl_streams[i], 0, sizeof(AtlStreamSlot));
			atl_streams[i].fd = fd;
			return &atl_streams[i];
		}
	return NULL;
}

JNIEXPORT jintArray JNICALL Java_android_hardware_camera2_CameraManager_nativeStreamOn(JNIEnv *env, jclass class, jint fd, jint fourcc, jint width, jint height)
{
	int result[4] = { 0, 0, 0, 0 };
	struct v4l2_format fmt;
	struct v4l2_requestbuffers req;
	AtlStreamSlot *slot;
	int i;

	memset(&fmt, 0, sizeof(fmt));
	fmt.type = V4L2_BUF_TYPE_VIDEO_CAPTURE;
	fmt.fmt.pix.width = (uint32_t)width;
	fmt.fmt.pix.height = (uint32_t)height;
	fmt.fmt.pix.pixelformat = (uint32_t)fourcc;
	fmt.fmt.pix.field = V4L2_FIELD_ANY;
	if (ioctl(fd, VIDIOC_S_FMT, &fmt) < 0) {
		result[0] = -errno;
		goto out;
	}
	memset(&req, 0, sizeof(req));
	req.count = 4;
	req.type = V4L2_BUF_TYPE_VIDEO_CAPTURE;
	req.memory = V4L2_MEMORY_MMAP;
	if (ioctl(fd, VIDIOC_REQBUFS, &req) < 0 || req.count == 0 || req.count > 8) {
		result[0] = -errno ? -errno : -EIO;
		goto out;
	}
	slot = atl_find_slot(fd, 1);
	if (!slot) {
		result[0] = -ENOMEM;
		goto out;
	}
	slot->nbufs = (int)req.count;
	slot->fourcc = fmt.fmt.pix.pixelformat;
	slot->width = (int)fmt.fmt.pix.width;
	slot->height = (int)fmt.fmt.pix.height;
	for (i = 0; i < slot->nbufs; i++) {
		struct v4l2_buffer buf;

		memset(&buf, 0, sizeof(buf));
		buf.type = V4L2_BUF_TYPE_VIDEO_CAPTURE;
		buf.memory = V4L2_MEMORY_MMAP;
		buf.index = (uint32_t)i;
		if (ioctl(fd, VIDIOC_QUERYBUF, &buf) < 0)
			goto fail;
		slot->len[i] = buf.length;
		slot->mem[i] = mmap(NULL, buf.length, PROT_READ | PROT_WRITE,
			MAP_SHARED, fd, buf.m.offset);
		if (slot->mem[i] == MAP_FAILED) {
			slot->mem[i] = NULL;
			goto fail;
		}
		if (ioctl(fd, VIDIOC_QBUF, &buf) < 0)
			goto fail;
	}
	{
		int type = V4L2_BUF_TYPE_VIDEO_CAPTURE;

		if (ioctl(fd, VIDIOC_STREAMON, &type) < 0) {
			result[0] = -errno;
			goto fail;
		}
	}
	slot->active = 1;
	result[1] = (int)slot->fourcc;
	result[2] = slot->width;
	result[3] = slot->height;
	goto out;

fail:
	result[0] = -errno ? -errno : -EIO;
	if (slot) {
		for (i = 0; i < slot->nbufs; i++)
			if (slot->mem[i])
				munmap(slot->mem[i], slot->len[i]);
		memset(slot, 0, sizeof(*slot));
		slot->fd = fd;
	}
out:;
	jintArray out = (*env)->NewIntArray(env, 4);

	if (out)
		(*env)->SetIntArrayRegion(env, out, 0, 4, result);
	return out;
}

JNIEXPORT jbyteArray JNICALL Java_android_hardware_camera2_CameraManager_nativeDequeueFrame(JNIEnv *env, jclass class, jint fd)
{
	AtlStreamSlot *slot = atl_find_slot(fd, 0);
	struct v4l2_buffer buf;
	struct pollfd pfd;
	jbyteArray result = NULL;
	int retries;

	if (!slot || !slot->active)
		return NULL;
	pfd.fd = fd;
	pfd.events = POLLIN;
	for (retries = 0; retries < 10; retries++) {
		int rc = poll(&pfd, 1, 200);

		if (rc > 0 && (pfd.revents & POLLIN))
			break;
		if (rc == 0)
			return NULL;
		if (rc < 0 && errno != EINTR)
			return NULL;
	}
	memset(&buf, 0, sizeof(buf));
	buf.type = V4L2_BUF_TYPE_VIDEO_CAPTURE;
	buf.memory = V4L2_MEMORY_MMAP;
	if (ioctl(fd, VIDIOC_DQBUF, &buf) < 0)
		return NULL;
	if (buf.index < (uint32_t)slot->nbufs && slot->mem[buf.index]) {
		result = (*env)->NewByteArray(env, (jsize)buf.bytesused);
		if (result && buf.bytesused > 0)
			(*env)->SetByteArrayRegion(env, result, 0,
				(jsize)buf.bytesused, slot->mem[buf.index]);
		if (ioctl(fd, VIDIOC_QBUF, &buf) < 0) {
			/* Buffer lost; the stream will fail on next dequeue. */
		}
	}
	return result;
}

JNIEXPORT void JNICALL Java_android_hardware_camera2_CameraManager_nativeStreamOff(JNIEnv *env, jclass class, jint fd)
{
	AtlStreamSlot *slot = atl_find_slot(fd, 0);
	int type = V4L2_BUF_TYPE_VIDEO_CAPTURE;
	int i;

	ioctl(fd, VIDIOC_STREAMOFF, &type);
	if (!slot)
		return;
	for (i = 0; i < slot->nbufs; i++)
		if (slot->mem[i])
			munmap(slot->mem[i], slot->len[i]);
	memset(slot, 0, sizeof(*slot));
	slot->fd = fd;
}
