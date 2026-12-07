package android.hardware;

/* GPU buffer handle. ATL has no gralloc backing store, so
 * buffers cannot be allocated here; this type exists so
 * direct-channel signatures link. Allocation-style calls
 * are absent rather than faked. */
public final class HardwareBuffer implements AutoCloseable {

	public static final int RGBA_8888 = 1;
	public static final int RGBX_8888 = 2;
	public static final int RGB_565 = 3;
	public static final int USAGE_CPU_READ_OFTEN = 0x13;
	public static final int USAGE_CPU_WRITE_OFTEN = 0x23;
	public static final int USAGE_GPU_COLOR_OUTPUT = 0x200;

	HardwareBuffer() {
	}

	@Override
	public void close() {
	}
}
