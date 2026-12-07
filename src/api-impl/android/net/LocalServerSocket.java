package android.net;

import java.io.FileDescriptor;
import java.io.IOException;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;

public class LocalServerSocket {

	private int fd = -1;
	private boolean closed;
	private LocalSocketAddress address;
	private int soTimeout;

	public LocalServerSocket() throws IOException {
	}

	public LocalServerSocket(String name) throws IOException {
		this(new LocalSocketAddress(name));
	}

	public LocalServerSocket(String name, LocalSocketAddress.Namespace namespace)
			throws IOException {
		this(new LocalSocketAddress(name, namespace));
	}

	public LocalServerSocket(LocalSocketAddress address) throws IOException {
		bind(address);
	}

	public LocalServerSocket(FileDescriptor fd) throws IOException {
		int adopted = nativeAdoptFd(fd);
		if (adopted < 0)
			throw new IOException("invalid file descriptor");
		this.fd = adopted;
	}

	public synchronized void bind(LocalSocketAddress address) throws IOException {
		if (closed)
			throw new SocketException("Socket closed");
		if (fd >= 0)
			throw new SocketException("already bound");
		String path = null;
		byte[] name = null;
		if (address.getNamespace() == LocalSocketAddress.Namespace.FILESYSTEM) {
			path = address.getName();
		} else {
			name = address.getFiniteLengthName();
			if (name == null && address.getName() != null)
				name = address.getName().getBytes(StandardCharsets.UTF_8);
		}
		int newFd = nativeBind(address.getNamespace().ordinal(), path, name);
		if (newFd < 0)
			throw new SocketException("failed to bind local socket " + address.getName());
		fd = newFd;
		this.address = address;
		if (soTimeout > 0)
			nativeSetSoTimeout(fd, soTimeout);
	}

	public synchronized LocalSocket accept() throws IOException {
		if (closed || fd < 0)
			throw new SocketException("Socket closed");
		int clientFd = nativeAccept(fd);
		if (clientFd < 0)
			throw new SocketException("failed to accept local socket");
		return LocalSocket.fromAcceptedFd(clientFd);
	}

	public synchronized void close() throws IOException {
		if (closed)
			return;
		closed = true;
		if (fd >= 0) {
			nativeClose(fd);
			fd = -1;
		}
	}

	public FileDescriptor getFileDescriptor() {
		return nativeGetFileDescriptor(fd);
	}

	public LocalSocketAddress getLocalSocketAddress() {
		return address;
	}

	public void setSoTimeout(int timeoutMs) throws IOException {
		soTimeout = timeoutMs;
		if (fd >= 0)
			nativeSetSoTimeout(fd, timeoutMs);
	}

	public int getSoTimeout() throws IOException {
		if (fd >= 0)
			return nativeGetSoTimeout(fd);
		return soTimeout;
	}

	private native int nativeBind(int namespace, String path, byte[] name);

	private native int nativeAccept(int fd);

	private native void nativeClose(int fd);

	private native void nativeSetSoTimeout(int fd, int timeoutMs);

	private native int nativeGetSoTimeout(int fd);

	private native int nativeAdoptFd(FileDescriptor fd);

	private native FileDescriptor nativeGetFileDescriptor(int fd);
}
