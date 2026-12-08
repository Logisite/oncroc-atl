package android.graphics;

public class ColorMatrixColorFilter extends ColorFilter {
	private final float[] matrix = new float[20];

	public ColorMatrixColorFilter(ColorMatrix matrix) {
		super();
		System.arraycopy(matrix.getArray(), 0, this.matrix, 0, 20);
	}

	public ColorMatrixColorFilter(float[] array) {
		super();
		System.arraycopy(array, 0, matrix, 0, 20);
	}

	public float[] getMatrix() {
		return matrix;
	}
}
