package android.service.notification;

import android.net.Uri;
import java.util.Objects;

public class Condition {

	public static final int STATE_FALSE = 0;
	public static final int STATE_TRUE = 1;
	public static final int STATE_UNKNOWN = 2;
	public static final int STATE_ERROR = 3;

	private final Uri id;
	private final String summary;
	private final String line1;
	private final String line2;
	private final int state;
	private final int flags;

	public Condition(Uri id, String summary, int state) {
		this(id, summary, null, null, state, 0);
	}

	public Condition(Uri id, String summary, int state, int flags) {
		this(id, summary, null, null, state, flags);
	}

	public Condition(Uri id, String summary, String line1, String line2, int state, int flags) {
		this.id = id;
		this.summary = summary;
		this.line1 = line1;
		this.line2 = line2;
		this.state = state;
		this.flags = flags;
	}

	public Condition(Uri id, String summary, String line1, String line2, int state, int flags,
			int extra) {
		this(id, summary, line1, line2, state, flags);
	}

	public Uri getId() {
		return id;
	}

	public String getSummary() {
		return summary;
	}

	public String getLine1() {
		return line1;
	}

	public String getLine2() {
		return line2;
	}

	public int getState() {
		return state;
	}

	public int getFlags() {
		return flags;
	}

	public Condition copy() {
		return new Condition(id, summary, line1, line2, state, flags);
	}

	public int describeContents() {
		return 0;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o)
			return true;
		if (!(o instanceof Condition))
			return false;
		Condition other = (Condition) o;
		return state == other.state
			&& flags == other.flags
			&& Objects.equals(id, other.id)
			&& Objects.equals(summary, other.summary)
			&& Objects.equals(line1, other.line1)
			&& Objects.equals(line2, other.line2);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id, summary, line1, line2, state, flags);
	}

	@Override
	public String toString() {
		return "Condition{id=" + id + ", summary=" + summary + ", state=" + state + "}";
	}
}
