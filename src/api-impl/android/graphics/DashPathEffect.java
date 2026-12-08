package android.graphics;

public class DashPathEffect extends PathEffect {
	private final float[] intervals;
	private final float phase;

	public DashPathEffect(float[] intervals, float phase) {
		this.intervals = intervals.clone();
		this.phase = phase;
	}

	public float[] getIntervals() {
		return intervals;
	}

	public float getPhase() {
		return phase;
	}
}
