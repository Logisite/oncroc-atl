package android.graphics.drawable.shapes;

import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import java.util.Objects;

/**
 * Defines an arc shape, drawn as a filled wedge of the bounding rect.
 */
public class ArcShape extends RectShape {
	private final float start_angle;
	private final float sweep_angle;

	public ArcShape(float startAngle, float sweepAngle) {
		start_angle = startAngle;
		sweep_angle = sweepAngle;
	}

	public final float getStartAngle() {
		return start_angle;
	}

	public final float getSweepAngle() {
		return sweep_angle;
	}

	@Override
	public void draw(Canvas canvas, Paint paint) {
		canvas.drawArc(rect(), start_angle, sweep_angle, true, paint);
	}

	@Override
	public void getOutline(Outline outline) {
		/* An arc has no simple outline; AOSP leaves it unchanged too. */
	}

	@Override
	public ArcShape clone() throws CloneNotSupportedException {
		return (ArcShape)super.clone();
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (o == null || getClass() != o.getClass()) {
			return false;
		}
		if (!super.equals(o)) {
			return false;
		}
		ArcShape arc = (ArcShape)o;
		return Float.compare(arc.start_angle, start_angle) == 0
			&& Float.compare(arc.sweep_angle, sweep_angle) == 0;
	}

	@Override
	public int hashCode() {
		return Objects.hash(super.hashCode(), start_angle, sweep_angle);
	}
}
