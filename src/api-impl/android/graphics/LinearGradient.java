package android.graphics;

/* Linear gradient shader with real storage. Positions may
 * be null (evenly spaced). The long[] constructor takes
 * Compose-packed ULong colors (AARRGGBB in the high word
 * lanes used by androidx.compose.ui.graphics.Color) and
 * normalizes them to ARGB ints. */
public class LinearGradient extends Shader {

	final float x0;
	final float y0;
	final float x1;
	final float y1;
	final int[] colors;
	final float[] positions;
	final TileMode tileMode;

	public LinearGradient(float x0, float y0, float x1, float y1, int[] colors, float[] positions, TileMode mode) {
		this.x0 = x0;
		this.y0 = y0;
		this.x1 = x1;
		this.y1 = y1;
		this.colors = colors != null ? colors.clone() : null;
		this.positions = positions != null ? positions.clone() : null;
		this.tileMode = mode != null ? mode : TileMode.CLAMP;
	}

	public LinearGradient(float x0, float y0, float x1, float y1, long[] colors, float[] positions, TileMode tile) {
		this.x0 = x0;
		this.y0 = y0;
		this.x1 = x1;
		this.y1 = y1;
		this.tileMode = tile != null ? tile : TileMode.CLAMP;
		this.positions = positions != null ? positions.clone() : null;
		if (colors == null) {
			this.colors = null;
		} else {
			// Compose packs 8-bit sRGB colors as ARGB in the
			// top 32 bits of the ULong (Color.argb shl 32);
			// wide-gamut half-float colors degrade to their
			// top-word approximation.
			this.colors = new int[colors.length];
			for (int i = 0; i < colors.length; i++)
				this.colors[i] = (int)(colors[i] >> 32);
		}
	}

	public LinearGradient(float x0, float y0, float x1, float y1, int color0, int color1, TileMode tile) {
		this(x0, y0, x1, y1, new int[] { color0, color1 }, null, tile);
	}
}
