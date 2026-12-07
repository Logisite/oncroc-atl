package android.accessibilityservice;

import android.graphics.Path;
import java.util.ArrayList;
import java.util.List;

/* A series of strokes an accessibility service asks the
 * system to perform as touches. */
public final class GestureDescription {

	public static final class StrokeDescription {
		private final Path path;
		private final long startTime;
		private final long duration;
		private final boolean willContinue;

		public StrokeDescription(Path path, long startTime, long duration) {
			this(path, startTime, duration, false);
		}

		public StrokeDescription(Path path, long startTime, long duration, boolean willContinue) {
			if (path == null)
				throw new NullPointerException("path must not be null");
			if (startTime < 0)
				throw new IllegalArgumentException("startTime must not be negative");
			if (duration < 0)
				throw new IllegalArgumentException("duration must not be negative");
			this.path = path;
			this.startTime = startTime;
			this.duration = duration;
			this.willContinue = willContinue;
		}

		public Path getPath() {
			return path;
		}

		public long getStartTime() {
			return startTime;
		}

		public long getDuration() {
			return duration;
		}

		public boolean willContinue() {
			return willContinue;
		}
	}

	public static final class Builder {
		private final List<StrokeDescription> strokes = new ArrayList<StrokeDescription>();

		public Builder addStroke(StrokeDescription strokeDescription) {
			if (strokeDescription == null)
				throw new NullPointerException("strokeDescription must not be null");
			strokes.add(strokeDescription);
			return this;
		}

		public GestureDescription build() {
			if (strokes.isEmpty())
				throw new IllegalStateException("Must have at least one stroke");
			return new GestureDescription(new ArrayList<StrokeDescription>(strokes));
		}
	}

	private final List<StrokeDescription> strokes;

	private GestureDescription(List<StrokeDescription> strokes) {
		this.strokes = strokes;
	}

	public List<StrokeDescription> getStrokeList() {
		return strokes;
	}
}
