#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <sys/socket.h>
#include <sys/time.h>
#include <sys/types.h>
#include <sys/un.h>
#include <unistd.h>

/* One oncrocd exchange: payload is already-framed authenticate +
 * request frames; returns the last response frame's payload, or
 * NULL on any transport failure (caller logs and drops - a
 * notification must never take the app down with it). */
static int oncroc_write_all(int fd, const unsigned char *buf, size_t len)
{
	while (len > 0) {
		ssize_t n = write(fd, buf, len);

		if (n <= 0)
			return -1;
		buf += n;
		len -= n;
	}
	return 0;
}

static int oncroc_read_exact(int fd, unsigned char *buf, size_t len)
{
	while (len > 0) {
		ssize_t n = read(fd, buf, len);

		if (n <= 0)
			return -1;
		buf += n;
		len -= n;
	}
	return 0;
}

static unsigned char *oncroc_read_frame(int fd, uint32_t *out_len)
{
	unsigned char hdr[4];
	uint32_t len;
	unsigned char *buf;

	if (oncroc_read_exact(fd, hdr, sizeof(hdr)) != 0)
		return NULL;
	len = ((uint32_t)hdr[0] << 24) | ((uint32_t)hdr[1] << 16) |
	      ((uint32_t)hdr[2] << 8) | (uint32_t)hdr[3];
	if (len > (1u << 20))
		return NULL;
	buf = malloc(len ? len : 1);
	if (!buf || oncroc_read_exact(fd, buf, len) != 0) {
		free(buf);
		return NULL;
	}
	*out_len = len;
	return buf;
}

JNIEXPORT jbyteArray JNICALL Java_android_app_OncrocBridge_nativeCall(JNIEnv *env, jclass clazz, jstring socket_path_jstr, jbyteArray payload_jb)
{
	const char *path = (*env)->GetStringUTFChars(env, socket_path_jstr, NULL);
	jsize payload_len = (*env)->GetArrayLength(env, payload_jb);
	unsigned char *payload = malloc(payload_len ? payload_len : 1);
	struct sockaddr_un addr;
	struct timeval tv;
	jbyteArray result = NULL;
	int fd = -1;

	if (!path || !payload)
		goto out;
	(*env)->GetByteArrayRegion(env, payload_jb, 0, payload_len, payload);
	if (strlen(path) >= sizeof(addr.sun_path))
		goto out;
	fd = socket(AF_UNIX, SOCK_STREAM, 0);
	if (fd < 0)
		goto out;
	tv.tv_sec = 3;
	tv.tv_usec = 0;
	setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &tv, sizeof(tv));
	setsockopt(fd, SOL_SOCKET, SO_SNDTIMEO, &tv, sizeof(tv));
	memset(&addr, 0, sizeof(addr));
	addr.sun_family = AF_UNIX;
	strcpy(addr.sun_path, path);
	if (connect(fd, (struct sockaddr *)&addr, sizeof(addr)) != 0)
		goto out;
	if (oncroc_write_all(fd, payload, payload_len) != 0)
		goto out;
	{
		uint32_t len1, len2;
		unsigned char *first = oncroc_read_frame(fd, &len1);
		unsigned char *second;

		if (!first)
			goto out;
		free(first);
		second = oncroc_read_frame(fd, &len2);
		if (!second)
			goto out;
		result = (*env)->NewByteArray(env, len2);
		if (result)
			(*env)->SetByteArrayRegion(env, result, 0, len2, second);
		free(second);
	}

out:
	if (fd >= 0)
		close(fd);
	free(payload);
	if (path)
		(*env)->ReleaseStringUTFChars(env, socket_path_jstr, path);
	return result;
}
