package android.graphics;

public class BlurMaskFilter extends MaskFilter {

	public static enum Blur {
		NORMAL,
		SOLID,
		OUTER,
		INNER,
	}
	;

	private final float radius;
	private final Blur blur;

	public BlurMaskFilter(float radius, Blur blur) {
		this.radius = radius;
		this.blur = blur;
	}

	public float getRadius() {
		return radius;
	}

	public Blur getBlur() {
		return blur;
	}
}
