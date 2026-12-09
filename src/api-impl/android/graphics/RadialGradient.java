package android.graphics;

/* Radial gradient shader with real storage. Positions may be null
 * (evenly spaced). The long[] constructor takes Compose-packed ULong
 * colors (AARRGGBB in the high word) and normalizes them to ARGB ints. */
public class RadialGradient extends Shader {

	final float cx;
	final float cy;
	final float radius;
	final int[] colors;
	final float[] positions;
	final TileMode tileMode;

	public RadialGradient(float centerX, float centerY, float radius, int[] colors, float[] positions, TileMode mode) {
		if (radius < 0)
			throw new IllegalArgumentException("radius must be > 0");
		if (colors == null || colors.length < 2)
			throw new IllegalArgumentException("needs >= 2 number of colors");
		if (positions != null && colors.length != positions.length)
			throw new IllegalArgumentException("color and position arrays must be of equal length");
		this.cx = centerX;
		this.cy = centerY;
		this.radius = radius;
		this.colors = colors.clone();
		this.positions = positions != null ? positions.clone() : null;
		this.tileMode = mode != null ? mode : TileMode.CLAMP;
	}

	public RadialGradient(float centerX, float centerY, float radius, int color0, int color1, TileMode mode) {
		this(centerX, centerY, radius, new int[] { color0, color1 }, null, mode);
	}

	public RadialGradient(float centerX, float centerY, float radius, long[] colors, float[] positions, TileMode mode) {
		this(centerX, centerY, radius, Shader.toArgb(colors), positions, mode);
	}
}
