package android.util;

import java.util.Objects;

/** Immutable range of comparable values, inclusive ends. */
public final class Range<T extends Comparable<? super T>> {

	private final T lower;
	private final T upper;

	public Range(T lower, T upper) {
		if (lower == null)
			throw new NullPointerException("lower must not be null");
		if (upper == null)
			throw new NullPointerException("upper must not be null");
		if (lower.compareTo(upper) > 0)
			throw new IllegalArgumentException("lower must be <= upper");
		this.lower = lower;
		this.upper = upper;
	}

	public static <T extends Comparable<? super T>> Range<T> create(T lower, T upper) {
		return new Range<T>(lower, upper);
	}

	public T getLower() {
		return lower;
	}

	public T getUpper() {
		return upper;
	}

	public boolean contains(T value) {
		return value != null && value.compareTo(lower) >= 0 && value.compareTo(upper) <= 0;
	}

	public T clamp(T value) {
		if (value.compareTo(lower) < 0)
			return lower;
		if (value.compareTo(upper) > 0)
			return upper;
		return value;
	}

	public Range<T> intersect(Range<T> other) {
		if (other == null)
			throw new NullPointerException("other must not be null");
		if (lower.compareTo(other.upper) > 0 || other.lower.compareTo(upper) > 0)
			return null;
		T newLower = lower.compareTo(other.lower) < 0 ? other.lower : lower;
		T newUpper = upper.compareTo(other.upper) > 0 ? other.upper : upper;
		return new Range<T>(newLower, newUpper);
	}

	public Range<T> extend(Range<T> other) {
		if (other == null)
			throw new NullPointerException("other must not be null");
		T newLower = lower.compareTo(other.lower) > 0 ? other.lower : lower;
		T newUpper = upper.compareTo(other.upper) < 0 ? other.upper : upper;
		return new Range<T>(newLower, newUpper);
	}

	@Override
	public boolean equals(Object other) {
		if (this == other)
			return true;
		if (!(other instanceof Range))
			return false;
		Range<?> that = (Range<?>) other;
		return Objects.equals(lower, that.lower) && Objects.equals(upper, that.upper);
	}

	@Override
	public int hashCode() {
		return Objects.hash(lower, upper);
	}

	@Override
	public String toString() {
		return "[" + lower + ", " + upper + "]";
	}
}
