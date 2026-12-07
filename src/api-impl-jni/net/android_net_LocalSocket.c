#include <errno.h>
#include <stdint.h>
#include <fcntl.h>
#include <jni.h>
#include <poll.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/socket.h>
#include <sys/time.h>
#include <sys/types.h>
#include <sys/un.h>
#include <unistd.h>

#ifndef SO_PEERCRED
#define SO_PEERCRED 17
#endif

/* Namespace ordinals mirror android.net.LocalSocketAddress.Namespace. */
#define NS_ABSTRACT 0
#define NS_RESERVED 1
#define NS_FILESYSTEM 2

static int fill_addr(int ns, const char *path, const unsigned char *name, jsize name_len,
		     struct sockaddr_un *addr, socklen_t *addr_len)
{
	memset(addr, 0, sizeof(*addr));
	addr->sun_family = AF_UNIX;
	if (ns == NS_FILESYSTEM) {
		if (!path || strlen(path) >= sizeof(addr->sun_path))
			return -1;
		strcpy(addr->sun_path, path);
		*addr_len = SUN_LEN(addr);
		return 0;
	}
	if (name_len < 0 || (size_t)name_len >= sizeof(addr->sun_path))
		return -1;
	if (ns == NS_RESERVED) {
		char buf[64];
		size_t copy = name_len < sizeof(buf) - 16 ? (size_t)name_len : sizeof(buf) - 16;

		memcpy(buf, "/dev/socket/", 12);
		memcpy(buf + 12, name, copy);
		buf[12 + copy] = '\0';
		if (strlen(buf) >= sizeof(addr->sun_path))
			return -1;
		strcpy(addr->sun_path, buf);
		*addr_len = SUN_LEN(addr);
		return 0;
	}
	/* ABSTRACT: leading NUL is part of the address. */
	addr->sun_path[0] = '\0';
	memcpy(addr->sun_path + 1, name, name_len);
	*addr_len = (socklen_t)(offsetof(struct sockaddr_un, sun_path) + 1 + name_len);
	return 0;
}

static int socket_type_for(int type)
{
	switch (type) {
	case 1:
		return SOCK_DGRAM;
	case 3:
		return SOCK_SEQPACKET;
	default:
		return SOCK_STREAM;
	}
}

static int do_connect(int fd, struct sockaddr_un *addr, socklen_t addr_len, int timeout_ms)
{
	if (timeout_ms <= 0)
		return connect(fd, (struct sockaddr *)addr, addr_len);
	int flags = fcntl(fd, F_GETFL, 0);

	if (flags < 0 || fcntl(fd, F_SETFL, flags | O_NONBLOCK) < 0)
		return -1;
	if (connect(fd, (struct sockaddr *)addr, addr_len) == 0)
		return 0;
	if (errno != EINPROGRESS)
		return -1;
	struct pollfd pfd = { .fd = fd, .events = POLLOUT };
	int rc;

	do {
		rc = poll(&pfd, 1, timeout_ms);
	} while (rc < 0 && errno == EINTR);
	if (rc <= 0)
		return -1;
	int err = 0;
	socklen_t err_len = sizeof(err);

	if (getsockopt(fd, SOL_SOCKET, SO_ERROR, &err, &err_len) != 0 || err != 0) {
		errno = err ? err : EIO;
		return -1;
	}
	fcntl(fd, F_SETFL, flags);
	return 0;
}

JNIEXPORT jint JNICALL Java_android_net_LocalSocket_nativeConnect(JNIEnv *env, jobject this,
	int ns, jstring path_jstr, jbyteArray name_jb, jint type, jint timeout_ms)
{
	const char *path = path_jstr ? (*env)->GetStringUTFChars(env, path_jstr, NULL) : NULL;
	jsize name_len = name_jb ? (*env)->GetArrayLength(env, name_jb) : 0;
	unsigned char *name = malloc(name_len ? name_len : 1);
	struct sockaddr_un addr;
	socklen_t addr_len = 0;
	int fd = -1, result = -1;

	if (name_jb && name)
		(*env)->GetByteArrayRegion(env, name_jb, 0, name_len, name);
	if (!name || fill_addr(ns, path, name, name_len, &addr, &addr_len) != 0)
		goto out;
	fd = socket(AF_UNIX, socket_type_for(type), 0);
	if (fd < 0)
		goto out;
	if (do_connect(fd, &addr, addr_len, timeout_ms) != 0) {
		close(fd);
		fd = -1;
		goto out;
	}
	result = fd;
	fd = -1;

out:
	if (fd >= 0)
		close(fd);
	free(name);
	if (path)
		(*env)->ReleaseStringUTFChars(env, path_jstr, path);
	return result;
}

JNIEXPORT jint JNICALL Java_android_net_LocalSocket_nativeBind(JNIEnv *env, jobject this,
	int ns, jstring path_jstr, jbyteArray name_jb, jint type, jboolean do_listen)
{
	const char *path = path_jstr ? (*env)->GetStringUTFChars(env, path_jstr, NULL) : NULL;
	jsize name_len = name_jb ? (*env)->GetArrayLength(env, name_jb) : 0;
	unsigned char *name = malloc(name_len ? name_len : 1);
	struct sockaddr_un addr;
	socklen_t addr_len = 0;
	int fd = -1, result = -1;

	if (name_jb && name)
		(*env)->GetByteArrayRegion(env, name_jb, 0, name_len, name);
	if (!name || fill_addr(ns, path, name, name_len, &addr, &addr_len) != 0)
		goto out;
	fd = socket(AF_UNIX, socket_type_for(type), 0);
	if (fd < 0)
		goto out;
	if (bind(fd, (struct sockaddr *)&addr, addr_len) != 0)
		goto out;
	if (do_listen && listen(fd, 50) != 0)
		goto out;
	result = fd;
	fd = -1;

out:
	if (fd >= 0)
		close(fd);
	free(name);
	if (path)
		(*env)->ReleaseStringUTFChars(env, path_jstr, path);
	return result;
}

JNIEXPORT jint JNICALL Java_android_net_LocalSocket_nativeRead(JNIEnv *env, jobject this,
	jint fd, jbyteArray buf_jb, jint off, jint len)
{
	unsigned char *tmp = malloc(len ? len : 1);
	ssize_t n;

	if (!tmp)
		return -1;
	n = read(fd, tmp, len);
	if (n > 0)
		(*env)->SetByteArrayRegion(env, buf_jb, off, n, tmp);
	free(tmp);
	return (jint)n;
}

JNIEXPORT jint JNICALL Java_android_net_LocalSocket_nativeWrite(JNIEnv *env, jobject this,
	jint fd, jbyteArray buf_jb, jint off, jint len)
{
	unsigned char *tmp = malloc(len ? len : 1);
	ssize_t n;

	if (!tmp)
		return -1;
	(*env)->GetByteArrayRegion(env, buf_jb, off, len, tmp);
	n = write(fd, tmp, len);
	free(tmp);
	return (jint)n;
}

JNIEXPORT jint JNICALL Java_android_net_LocalSocket_nativeAvailable(JNIEnv *env, jobject this, jint fd)
{
	int count = 0;

	if (ioctl(fd, FIONREAD, &count) != 0)
		return 0;
	return count;
}

JNIEXPORT void JNICALL Java_android_net_LocalSocket_nativeClose(JNIEnv *env, jobject this, jint fd)
{
	if (fd >= 0)
		close(fd);
}

JNIEXPORT void JNICALL Java_android_net_LocalSocket_nativeShutdown(JNIEnv *env, jobject this,
	jint fd, jboolean read_side)
{
	if (fd >= 0)
		shutdown(fd, read_side ? SHUT_RD : SHUT_WR);
}

JNIEXPORT void JNICALL Java_android_net_LocalSocket_nativeSetSoTimeout(JNIEnv *env, jobject this,
	jint fd, jint timeout_ms)
{
	struct timeval tv;

	if (fd < 0)
		return;
	tv.tv_sec = timeout_ms / 1000;
	tv.tv_usec = (timeout_ms % 1000) * 1000;
	setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &tv, sizeof(tv));
	setsockopt(fd, SOL_SOCKET, SO_SNDTIMEO, &tv, sizeof(tv));
}

JNIEXPORT jint JNICALL Java_android_net_LocalSocket_nativeGetSoTimeout(JNIEnv *env, jobject this, jint fd)
{
	struct timeval tv;
	socklen_t len = sizeof(tv);

	if (fd < 0 || getsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &tv, &len) != 0)
		return 0;
	return (jint)(tv.tv_sec * 1000 + tv.tv_usec / 1000);
}

JNIEXPORT jint JNICALL Java_android_net_LocalSocket_nativeGetSockOptInt(JNIEnv *env, jobject this,
	jint fd, jint opt)
{
	int value = 0;
	socklen_t len = sizeof(value);
	int level_opt = opt == 0 ? SO_RCVBUF : SO_SNDBUF;

	if (fd < 0 || getsockopt(fd, SOL_SOCKET, level_opt, &value, &len) != 0)
		return 0;
	return value;
}

JNIEXPORT void JNICALL Java_android_net_LocalSocket_nativeSetSockOptInt(JNIEnv *env, jobject this,
	jint fd, jint opt, jint value)
{
	int level_opt = opt == 0 ? SO_RCVBUF : SO_SNDBUF;

	if (fd >= 0)
		setsockopt(fd, SOL_SOCKET, level_opt, &value, sizeof(value));
}

JNIEXPORT jintArray JNICALL Java_android_net_LocalSocket_nativePeerCredentials(JNIEnv *env, jobject this, jint fd)
{
	struct {
		int32_t pid;
		uint32_t uid;
		uint32_t gid;
	} cred;
	socklen_t len = sizeof(cred);
	jintArray result;
	jint values[3];

	if (fd < 0 || getsockopt(fd, SOL_SOCKET, SO_PEERCRED, &cred, &len) != 0)
		return NULL;
	values[0] = (jint)cred.pid;
	values[1] = (jint)cred.uid;
	values[2] = (jint)cred.gid;
	result = (*env)->NewIntArray(env, 3);
	if (result)
		(*env)->SetIntArrayRegion(env, result, 0, 3, values);
	return result;
}

JNIEXPORT jobject JNICALL Java_android_net_LocalSocket_nativeGetFileDescriptor(JNIEnv *env, jobject this, jint fd)
{
	jclass cls = (*env)->FindClass(env, "java/io/FileDescriptor");
	jobject obj;
	jfieldID field;

	if (!cls)
		return NULL;
	jmethodID ctor = (*env)->GetMethodID(env, cls, "<init>", "()V");
	if (!ctor)
		return NULL;
	obj = (*env)->NewObject(env, cls, ctor);
	if (!obj)
		return NULL;
	field = (*env)->GetFieldID(env, cls, "descriptor", "I");
	if (!field) {
		(*env)->ExceptionClear(env);
		field = (*env)->GetFieldID(env, cls, "fd", "I");
		if (!field) {
			(*env)->ExceptionClear(env);
			return obj;
		}
	}
	(*env)->SetIntField(env, obj, field, fd);
	return obj;
}
