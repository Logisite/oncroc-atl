package android.graphics;

/** Format constants for image buffers. */
public class ImageFormat {

	public static final int UNKNOWN = 0;
	public static final int RGB_565 = 4;
	public static final int NV16 = 16;
	public static final int NV21 = 17;
	public static final int RAW_SENSOR = 32;
	public static final int PRIVATE = 34;
	public static final int YUV_420_888 = 35;
	public static final int RAW_PRIVATE = 36;
	public static final int RAW10 = 37;
	public static final int RAW12 = 38;
	public static final int FLEX_RGB_888 = 41;
	public static final int FLEX_RGBA_8888 = 42;
	public static final int JPEG = 256;
	public static final int DEPTH_POINT_CLOUD = 257;
	public static final int Y8 = 538982489;
	public static final int JPEG_R = 4101;
	public static final int HEIC_ULTRAHDR = 4102;

	private ImageFormat() {
	}

	public static int getBitsPerPixel(int format) throws IllegalArgumentException {
		switch (format) {
		case UNKNOWN:
		case PRIVATE:
			return 0;
		case RGB_565:
			return 16;
		case NV16:
		case NV21:
		case YUV_420_888:
			return 12;
		case RAW_SENSOR:
		case RAW_PRIVATE:
		case RAW10:
		case RAW12:
			return 10;
		case JPEG:
			return 8;
		case Y8:
			return 8;
		default:
			throw new IllegalArgumentException("Unknown format: " + format);
		}
	}
}
