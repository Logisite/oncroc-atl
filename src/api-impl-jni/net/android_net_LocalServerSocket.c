#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include <sys/socket.h>
#include <sys/time.h>
#include <sys/types.h>
#include <sys/un.h>
#include <unistd.h>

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
	addr->sun_path[0] = '\0';
	memcpy(addr->sun_path + 1, name, name_len);
	*addr_len = (socklen_t)(offsetof(struct sockaddr_un, sun_path) + 1 + name_len);
	return 0;
}

JNIEXPORT jint JNICALL Java_android_net_LocalServerSocket_nativeBind(JNIEnv *env, jobject this,
	int ns, jstring path_jstr, jbyteArray name_jb)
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
	fd = socket(AF_UNIX, SOCK_STREAM, 0);
	if (fd < 0)
		goto out;
	if (bind(fd, (struct sockaddr *)&addr, addr_len) != 0)
		goto out;
	if (listen(fd, 50) != 0)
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

JNIEXPORT jint JNICALL Java_android_net_LocalServerSocket_nativeAccept(JNIEnv *env, jobject this, jint fd)
{
	if (fd < 0)
		return -1;
	return accept(fd, NULL, NULL);
}

JNIEXPORT void JNICALL Java_android_net_LocalServerSocket_nativeClose(JNIEnv *env, jobject this, jint fd)
{
	if (fd >= 0)
		close(fd);
}

JNIEXPORT void JNICALL Java_android_net_LocalServerSocket_nativeSetSoTimeout(JNIEnv *env, jobject this,
	jint fd, jint timeout_ms)
{
	struct timeval tv;

	if (fd < 0)
		return;
	tv.tv_sec = timeout_ms / 1000;
	tv.tv_usec = (timeout_ms % 1000) * 1000;
	setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &tv, sizeof(tv));
}

JNIEXPORT jint JNICALL Java_android_net_LocalServerSocket_nativeGetSoTimeout(JNIEnv *env, jobject this, jint fd)
{
	struct timeval tv;
	socklen_t len = sizeof(tv);

	if (fd < 0 || getsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, &tv, &len) != 0)
		return 0;
	return (jint)(tv.tv_sec * 1000 + tv.tv_usec / 1000);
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

JNIEXPORT jint JNICALL Java_android_net_LocalServerSocket_nativeAdoptFd(JNIEnv *env, jobject this, jobject fd_obj)
{
	jclass cls;
	jfieldID field;

	if (!fd_obj)
		return -1;
	cls = (*env)->GetObjectClass(env, fd_obj);
	if (!cls)
		return -1;
	field = fd_field(env, cls);
	if (!field)
		return -1;
	return (*env)->GetIntField(env, fd_obj, field);
}

JNIEXPORT jobject JNICALL Java_android_net_LocalServerSocket_nativeGetFileDescriptor(JNIEnv *env, jobject this, jint fd)
{
	jclass cls = (*env)->FindClass(env, "java/io/FileDescriptor");
	jobject obj;
	jfieldID field;
	jmethodID ctor;

	if (!cls)
		return NULL;
	ctor = (*env)->GetMethodID(env, cls, "<init>", "()V");
	if (!ctor)
		return NULL;
	obj = (*env)->NewObject(env, cls, ctor);
	if (!obj)
		return NULL;
	field = fd_field(env, cls);
	if (field)
		(*env)->SetIntField(env, obj, field, fd);
	return obj;
}
