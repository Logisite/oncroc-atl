package android.graphics;

public class Shader {

	public enum TileMode {
		CLAMP,
		MIRROR,
		REPEAT
	}

	protected void init(long ni) {
	}

	/* Compose packs 8-bit sRGB colors as ARGB in the top 32 bits of a
	 * ULong (Color.argb shl 32); wide-gamut half-float colors degrade
	 * to their top-word approximation. */
	static int[] toArgb(long[] colors) {
		if (colors == null)
			return null;
		int[] argb = new int[colors.length];
		for (int i = 0; i < colors.length; i++)
			argb[i] = (int)(colors[i] >> 32);
		return argb;
	}

	public void setLocalMatrix(Matrix matrix) {}

	protected void copyLocalMatrix(Shader dest) {}
}
