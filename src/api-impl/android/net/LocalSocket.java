package android.net;

import java.io.FileDescriptor;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;

public class LocalSocket {

	public static final int SOCKET_DGRAM = 1;
	public static final int SOCKET_STREAM = 2;
	public static final int SOCKET_SEQPACKET = 3;

	private int fd = -1;
	private final int type;
	private LocalSocketAddress address;
	private LocalSocketAddress localAddress;
	private boolean connected;
	private boolean bound;
	private boolean closed;
	private boolean inputShutdown;
	private boolean outputShutdown;
	private int soTimeout;
	private InputStream inputStream;
	private OutputStream outputStream;
	// Descriptors staged by setFileDescriptorsForSend; the
	// next non-empty write carries them via SCM_RIGHTS.
	private FileDescriptor[] sendFds;
	// Bytes taken off the wire by getAncillaryFileDescriptors
	// (recvmsg) ahead of read(): ancillary data rides on the
	// first bytes of a segment, so capturing it means those
	// bytes must be replayed to the reader from here.
	private byte[] pushback = new byte[0];
	private int pushbackPos;
	private int pushbackLen;

	public LocalSocket() {
		this.type = SOCKET_STREAM;
	}

	public LocalSocket(int type) {
		if (type != SOCKET_DGRAM && type != SOCKET_STREAM && type != SOCKET_SEQPACKET)
			throw new IllegalArgumentException("Invalid socket type " + type);
		this.type = type;
	}

	static LocalSocket fromAcceptedFd(int fd) {
		LocalSocket socket = new LocalSocket();
		socket.fd = fd;
		socket.connected = true;
		socket.bound = true;
		return socket;
	}

	private byte[][] addressParts(LocalSocketAddress addr) {
		// Returns {filesystemPathBytes or null, abstract/reserved name bytes or null}
		if (addr.getNamespace() == LocalSocketAddress.Namespace.FILESYSTEM)
			return new byte[][] { addr.getName().getBytes(StandardCharsets.UTF_8), null };
		byte[] name = addr.getFiniteLengthName();
		if (name == null && addr.getName() != null)
			name = addr.getName().getBytes(StandardCharsets.UTF_8);
		return new byte[][] { null, name };
	}

	public synchronized void bind(LocalSocketAddress address) throws IOException {
		if (closed)
			throw new SocketException("Socket closed");
		if (fd >= 0)
			throw new SocketException("already bound");
		byte[][] parts = addressParts(address);
		int newFd = nativeBind(address.getNamespace().ordinal(),
			parts[0] != null ? new String(parts[0], StandardCharsets.UTF_8) : null,
			parts[1], type, false);
		if (newFd < 0)
			throw new SocketException("failed to bind local socket " + address.getName());
		fd = newFd;
		bound = true;
		localAddress = address;
		if (soTimeout > 0)
			nativeSetSoTimeout(fd, soTimeout);
	}

	public synchronized void connect(LocalSocketAddress address) throws IOException {
		connect(address, 0);
	}

	public synchronized void connect(LocalSocketAddress address, int timeoutMs) throws IOException {
		if (closed)
			throw new SocketException("Socket closed");
		if (connected)
			throw new SocketException("already connected");
		byte[][] parts = addressParts(address);
		int newFd = nativeConnect(address.getNamespace().ordinal(),
			parts[0] != null ? new String(parts[0], StandardCharsets.UTF_8) : null,
			parts[1], type, timeoutMs);
		if (newFd < 0)
			throw new SocketException("failed to connect local socket " + address.getName());
		fd = newFd;
		this.address = address;
		connected = true;
		bound = true;
		if (soTimeout > 0)
			nativeSetSoTimeout(fd, soTimeout);
	}

	public synchronized void close() throws IOException {
		if (closed)
			return;
		closed = true;
		connected = false;
		if (fd >= 0) {
			nativeClose(fd);
			fd = -1;
		}
	}

	public void shutdownInput() throws IOException {
		if (fd >= 0) {
			nativeShutdown(fd, true);
			inputShutdown = true;
		}
	}

	public void shutdownOutput() throws IOException {
		if (fd >= 0) {
			nativeShutdown(fd, false);
			outputShutdown = true;
		}
	}

	public boolean isInputShutdown() {
		return inputShutdown;
	}

	public boolean isOutputShutdown() {
		return outputShutdown;
	}

	public synchronized boolean isBound() {
		return bound;
	}

	public boolean isClosed() {
		return closed;
	}

	public synchronized boolean isConnected() {
		return connected && fd >= 0;
	}

	public InputStream getInputStream() throws IOException {
		if (closed)
			throw new SocketException("Socket closed");
		if (!connected)
			throw new SocketException("Socket not connected");
		if (inputStream == null)
			inputStream = new LocalSocketInputStream();
		return inputStream;
	}

	public OutputStream getOutputStream() throws IOException {
		if (closed)
			throw new SocketException("Socket closed");
		if (!connected)
			throw new SocketException("Socket not connected");
		if (outputStream == null)
			outputStream = new LocalSocketOutputStream();
		return outputStream;
	}

	public FileDescriptor getFileDescriptor() {
		return nativeGetFileDescriptor(fd);
	}

	public FileDescriptor[] getAncillaryFileDescriptors() throws IOException {
		if (fd < 0)
			throw new SocketException("Socket closed");
		byte[] buf = new byte[8192];
		int[] count = new int[1];
		FileDescriptor[] fds = nativeRecvAncillary(fd, soTimeout, buf, count);
		if (count[0] > 0) {
			// Replay these bytes to read() before anything
			// still in the kernel, preserving stream order.
			int remaining = pushbackLen - pushbackPos;
			byte[] merged = new byte[remaining + count[0]];
			System.arraycopy(pushback, pushbackPos, merged, 0, remaining);
			System.arraycopy(buf, 0, merged, remaining, count[0]);
			pushback = merged;
			pushbackPos = 0;
			pushbackLen = merged.length;
		}
		if (fds != null && fds.length > 0)
			return fds;
		return null;
	}

	public void setFileDescriptorsForSend(FileDescriptor[] fds) throws IOException {
		if (closed)
			throw new SocketException("Socket closed");
		if (fds == null || fds.length == 0) {
			sendFds = null;
			return;
		}
		if (fds.length > 253)
			throw new SocketException("too many ancillary file descriptors: " + fds.length);
		sendFds = fds.clone();
	}

	public Credentials getPeerCredentials() throws IOException {
		if (fd < 0)
			throw new SocketException("not connected");
		int[] cred = nativePeerCredentials(fd);
		if (cred == null)
			throw new SocketException("failed to get peer credentials");
		// native returns {pid, uid, gid}; Credentials takes (uid, pid, gid)
		return new Credentials(cred[1], cred[0], cred[2]);
	}

	public LocalSocketAddress getLocalSocketAddress() {
		return localAddress;
	}

	public LocalSocketAddress getRemoteSocketAddress() {
		return address;
	}

	public int getReceiveBufferSize() throws IOException {
		if (fd < 0)
			throw new SocketException("Socket closed");
		return nativeGetSockOptInt(fd, 0);
	}

	public void setReceiveBufferSize(int size) throws IOException {
		if (fd < 0)
			throw new SocketException("Socket closed");
		nativeSetSockOptInt(fd, 0, size);
	}

	public int getSendBufferSize() throws IOException {
		if (fd < 0)
			throw new SocketException("Socket closed");
		return nativeGetSockOptInt(fd, 1);
	}

	public void setSendBufferSize(int size) throws IOException {
		if (fd < 0)
			throw new SocketException("Socket closed");
		nativeSetSockOptInt(fd, 1, size);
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

	private class LocalSocketInputStream extends InputStream {
		@Override
		public int read() throws IOException {
			byte[] one = new byte[1];
			int n = read(one, 0, 1);
			return n < 0 ? -1 : (one[0] & 0xff);
		}

		@Override
		public int read(byte[] b, int off, int len) throws IOException {
			if (pushbackPos < pushbackLen) {
				int n = Math.min(len, pushbackLen - pushbackPos);
				System.arraycopy(pushback, pushbackPos, b, off, n);
				pushbackPos += n;
				return n;
			}
			if (fd < 0)
				throw new SocketException("Socket closed");
			int n = nativeRead(fd, b, off, len);
			if (n < 0)
				throw new SocketException("Read failed");
			return n == 0 ? -1 : n;
		}

		@Override
		public int available() throws IOException {
			int buffered = pushbackLen - pushbackPos;
			return buffered + (fd >= 0 ? nativeAvailable(fd) : 0);
		}

		@Override
		public void close() throws IOException {
			LocalSocket.this.close();
		}
	}

	private class LocalSocketOutputStream extends OutputStream {
		@Override
		public void write(int b) throws IOException {
			write(new byte[] { (byte) b }, 0, 1);
		}

		@Override
		public void write(byte[] b, int off, int len) throws IOException {
			if (fd < 0)
				throw new SocketException("Socket closed");
			int done = 0;
			while (done < len) {
				int n;
				if (sendFds != null) {
					// Descriptors ride on this first chunk
					// only; later chunks are plain writes.
					FileDescriptor[] carried = sendFds;
					sendFds = null;
					n = nativeWriteWithFds(fd, b, off + done, len - done, carried);
				} else {
					n = nativeWrite(fd, b, off + done, len - done);
				}
				if (n <= 0)
					throw new SocketException("Write failed");
				done += n;
			}
		}

		@Override
		public void flush() throws IOException {
			// Writes are direct syscalls; nothing buffered.
		}

		@Override
		public void close() throws IOException {
			LocalSocket.this.close();
		}
	}

	private native int nativeConnect(int namespace, String path, byte[] name, int type, int timeoutMs);

	private native int nativeBind(int namespace, String path, byte[] name, int type, boolean listen);

	private native int nativeRead(int fd, byte[] buf, int off, int len);

	private native int nativeWrite(int fd, byte[] buf, int off, int len);

	private native int nativeAvailable(int fd);

	private native void nativeClose(int fd);

	private native void nativeShutdown(int fd, boolean read);

	private native void nativeSetSoTimeout(int fd, int timeoutMs);

	private native int nativeGetSoTimeout(int fd);

	private native int nativeGetSockOptInt(int fd, int opt);

	private native void nativeSetSockOptInt(int fd, int opt, int value);

	private native int[] nativePeerCredentials(int fd);

	private native FileDescriptor nativeGetFileDescriptor(int fd);

	private native int nativeWriteWithFds(int fd, byte[] buf, int off, int len, FileDescriptor[] fds);

	private native FileDescriptor[] nativeRecvAncillary(int fd, int timeoutMs, byte[] buf, int[] countOut);
}
