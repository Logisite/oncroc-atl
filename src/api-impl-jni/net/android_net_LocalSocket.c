#define _GNU_SOURCE 1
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

static jfieldID fd_field(JNIEnv *env, jclass cls)
{
	jfieldID field = (*env)->GetFieldID(env, cls, "descriptor", "I");

	if (!field) {
		(*env)->ExceptionClear(env);
		field = (*env)->GetFieldID(env, cls, "fd", "I");
		if (!field)
			(*env)->ExceptionClear(env);
	}
	return field;
}

static jobject make_fd_object(JNIEnv *env, int raw_fd)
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
	field = fd_field(env, cls);
	if (!field)
		return obj;
	(*env)->SetIntField(env, obj, field, raw_fd);
	return obj;
}

static int raw_fd_of(JNIEnv *env, jobject fd_obj)
{
	jclass cls = (*env)->GetObjectClass(env, fd_obj);
	jfieldID field;

	if (!cls)
		return -1;
	field = fd_field(env, cls);
	if (!field)
		return -1;
	return (*env)->GetIntField(env, fd_obj, field);
}

JNIEXPORT jobject JNICALL Java_android_net_LocalSocket_nativeGetFileDescriptor(JNIEnv *env, jobject this, jint fd)
{
	return make_fd_object(env, fd);
}

#define ANCILLARY_MAX_FDS 253

/* Send one chunk with SCM_RIGHTS attached. The Java layer
 * stages descriptors with setFileDescriptorsForSend and the
 * next non-empty write carries them, exactly like AOSP. */
JNIEXPORT jint JNICALL Java_android_net_LocalSocket_nativeWriteWithFds(JNIEnv *env, jobject this,
	jint fd, jbyteArray buf_jb, jint off, jint len, jobjectArray fds_ja)
{
	jsize nfds = fds_ja ? (*env)->GetArrayLength(env, fds_ja) : 0;
	unsigned char *tmp = malloc(len ? len : 1);
	int *raw_fds = malloc(sizeof(int) * (nfds ? nfds : 1));
	char *control = malloc(CMSG_SPACE(sizeof(int) * (nfds ? nfds : 1)));
	struct iovec iov;
	struct msghdr msg;
	struct cmsghdr *cmsg;
	ssize_t n;
	jsize i;

	if (!tmp || !raw_fds || !control || nfds < 1 || nfds > ANCILLARY_MAX_FDS) {
		free(tmp);
		free(raw_fds);
		free(control);
		return -1;
	}
	for (i = 0; i < nfds; i++) {
		jobject fd_obj = (*env)->GetObjectArrayElement(env, fds_ja, i);
		raw_fds[i] = fd_obj ? raw_fd_of(env, fd_obj) : -1;
		if (raw_fds[i] < 0) {
			free(tmp);
			free(raw_fds);
			free(control);
			return -1;
		}
	}
	(*env)->GetByteArrayRegion(env, buf_jb, off, len, tmp);
	iov.iov_base = tmp;
	iov.iov_len = (size_t)len;
	memset(&msg, 0, sizeof(msg));
	msg.msg_iov = &iov;
	msg.msg_iovlen = 1;
	msg.msg_control = control;
	msg.msg_controllen = CMSG_SPACE(sizeof(int) * (size_t)nfds);
	cmsg = CMSG_FIRSTHDR(&msg);
	cmsg->cmsg_level = SOL_SOCKET;
	cmsg->cmsg_type = SCM_RIGHTS;
	cmsg->cmsg_len = CMSG_LEN(sizeof(int) * (size_t)nfds);
	memcpy(CMSG_DATA(cmsg), raw_fds, sizeof(int) * (size_t)nfds);
	do {
		n = sendmsg(fd, &msg, 0);
	} while (n < 0 && errno == EINTR);
	free(tmp);
	free(raw_fds);
	free(control);
	return (jint)n;
}

/* Poll until readable (or timeout), then recvmsg one segment:
 * data lands in buf_jb (countOut[0] = byte count, -1 on
 * timeout/EOF/error) and any SCM_RIGHTS descriptors come
 * back as FileDescriptor objects. The Java layer keeps the
 * buffered bytes as pushback so a following read() still
 * sees the same stream. */
JNIEXPORT jobjectArray JNICALL Java_android_net_LocalSocket_nativeRecvAncillary(JNIEnv *env, jobject this,
	jint fd, jint timeout_ms, jbyteArray buf_jb, jintArray count_out)
{
	struct pollfd pfd;
	unsigned char *tmp = NULL;
	char *control = malloc(CMSG_SPACE(sizeof(int) * ANCILLARY_MAX_FDS));
	int *received = malloc(sizeof(int) * ANCILLARY_MAX_FDS);
	struct iovec iov;
	struct msghdr msg;
	struct cmsghdr *cmsg;
	jsize cap = buf_jb ? (*env)->GetArrayLength(env, buf_jb) : 0;
	ssize_t n;
	int rc;
	int count = -1;
	int nreceived = 0;
	jobjectArray result = NULL;

	if (!control || !received || fd < 0 || cap < 1)
		goto out;
	tmp = malloc((size_t)cap);
	if (!tmp)
		goto out;
	pfd.fd = fd;
	pfd.events = POLLIN;
	pfd.revents = 0;
	/* A zero SO timeout means block forever (poll wants -1). */
	do {
		rc = poll(&pfd, 1, timeout_ms <= 0 ? -1 : timeout_ms);
	} while (rc < 0 && errno == EINTR);
	if (rc <= 0 || !(pfd.revents & (POLLIN | POLLHUP)))
		goto out;
	iov.iov_base = tmp;
	iov.iov_len = (size_t)cap;
	memset(&msg, 0, sizeof(msg));
	msg.msg_iov = &iov;
	msg.msg_iovlen = 1;
	msg.msg_control = control;
	msg.msg_controllen = CMSG_SPACE(sizeof(int) * ANCILLARY_MAX_FDS);
	do {
		n = recvmsg(fd, &msg, MSG_CMSG_CLOEXEC);
	} while (n < 0 && errno == EINTR);
	if (n <= 0)
		goto out;
	count = (int)n;
	(*env)->SetByteArrayRegion(env, buf_jb, 0, (jsize)n, tmp);
	for (cmsg = CMSG_FIRSTHDR(&msg); cmsg; cmsg = CMSG_NXTHDR(&msg, cmsg)) {
		if (cmsg->cmsg_level == SOL_SOCKET && cmsg->cmsg_type == SCM_RIGHTS) {
			size_t nfds = (cmsg->cmsg_len - CMSG_LEN(0)) / sizeof(int);
			size_t i;

			for (i = 0; i < nfds && nreceived < ANCILLARY_MAX_FDS; i++)
				received[nreceived++] = ((int *)CMSG_DATA(cmsg))[i];
			/* Anything past our table cannot happen (senders
			 * are capped at the same 253), but never leak a
			 * descriptor the kernel handed us. */
			for (; i < nfds; i++)
				close(((int *)CMSG_DATA(cmsg))[i]);
		}
	}
	if (nreceived > 0) {
		jclass fd_cls = (*env)->FindClass(env, "java/io/FileDescriptor");

		result = (*env)->NewObjectArray(env, nreceived, fd_cls, NULL);
		if (result) {
			int i;

			for (i = 0; i < nreceived; i++) {
				jobject fd_obj = make_fd_object(env, received[i]);

				if (fd_obj)
					(*env)->SetObjectArrayElement(env, result, i, fd_obj);
			}
		} else {
			int i;

			for (i = 0; i < nreceived; i++)
				close(received[i]);
		}
	}

out:
	if (count_out) {
		jint value = (jint)count;

		(*env)->SetIntArrayRegion(env, count_out, 0, 1, &value);
	}
	free(tmp);
	free(control);
	free(received);
	return result;
}
