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
