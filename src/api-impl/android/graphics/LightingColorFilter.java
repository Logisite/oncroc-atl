package android.graphics;

public class LightingColorFilter extends ColorFilter {
	private final int mul_color;
	private final int add_color;

	public LightingColorFilter(int mulColor, int addColor) {
		mul_color = mulColor;
		add_color = addColor;
	}

	public int getColorMultiply() {
		return mul_color;
	}

	public int getColorAdd() {
		return add_color;
	}
}
