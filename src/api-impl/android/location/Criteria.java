package android.location;

import android.os.Parcel;
import android.os.Parcelable;

/* Selection criteria for picking a location provider. */
public class Criteria implements Parcelable {

	public static final int NO_REQUIREMENT = 0;
	public static final int POWER_LOW = 1;
	public static final int POWER_MEDIUM = 2;
	public static final int POWER_HIGH = 3;
	public static final int ACCURACY_FINE = 1;
	public static final int ACCURACY_COARSE = 2;
	public static final int ACCURACY_LOW = 1;
	public static final int ACCURACY_MEDIUM = 2;
	public static final int ACCURACY_HIGH = 3;

	private int accuracy = NO_REQUIREMENT;
	private int powerRequirement = NO_REQUIREMENT;
	private boolean costAllowed = true;
	private boolean speedRequired;
	private boolean altitudeRequired;
	private boolean bearingRequired;
	private int horizontalAccuracy = NO_REQUIREMENT;
	private int verticalAccuracy = NO_REQUIREMENT;
	private int speedAccuracy = NO_REQUIREMENT;
	private int bearingAccuracy = NO_REQUIREMENT;

	public Criteria() {
	}

	public Criteria(Criteria criteria) {
		if (criteria != null) {
			accuracy = criteria.accuracy;
			powerRequirement = criteria.powerRequirement;
			costAllowed = criteria.costAllowed;
			speedRequired = criteria.speedRequired;
			altitudeRequired = criteria.altitudeRequired;
			bearingRequired = criteria.bearingRequired;
			horizontalAccuracy = criteria.horizontalAccuracy;
			verticalAccuracy = criteria.verticalAccuracy;
			speedAccuracy = criteria.speedAccuracy;
			bearingAccuracy = criteria.bearingAccuracy;
		}
	}

	private Criteria(Parcel in) {
		accuracy = in.readInt();
		powerRequirement = in.readInt();
		costAllowed = in.readInt() != 0;
		speedRequired = in.readInt() != 0;
		altitudeRequired = in.readInt() != 0;
		bearingRequired = in.readInt() != 0;
		horizontalAccuracy = in.readInt();
		verticalAccuracy = in.readInt();
		speedAccuracy = in.readInt();
		bearingAccuracy = in.readInt();
	}

	public void setAccuracy(int accuracy) {
		this.accuracy = accuracy;
	}

	public int getAccuracy() {
		return accuracy;
	}

	public void setPowerRequirement(int powerRequirement) {
		this.powerRequirement = powerRequirement;
	}

	public int getPowerRequirement() {
		return powerRequirement;
	}

	public void setCostAllowed(boolean allowed) {
		costAllowed = allowed;
	}

	public boolean isCostAllowed() {
		return costAllowed;
	}

	public void setSpeedRequired(boolean required) {
		speedRequired = required;
	}

	public boolean isSpeedRequired() {
		return speedRequired;
	}

	public void setAltitudeRequired(boolean required) {
		altitudeRequired = required;
	}

	public boolean isAltitudeRequired() {
		return altitudeRequired;
	}

	public void setBearingRequired(boolean required) {
		bearingRequired = required;
	}

	public boolean isBearingRequired() {
		return bearingRequired;
	}

	public void setHorizontalAccuracy(int accuracy) {
		horizontalAccuracy = accuracy;
	}

	public int getHorizontalAccuracy() {
		return horizontalAccuracy;
	}

	public void setVerticalAccuracy(int accuracy) {
		verticalAccuracy = accuracy;
	}

	public int getVerticalAccuracy() {
		return verticalAccuracy;
	}

	public void setSpeedAccuracy(int accuracy) {
		speedAccuracy = accuracy;
	}

	public int getSpeedAccuracy() {
		return speedAccuracy;
	}

	public void setBearingAccuracy(int accuracy) {
		bearingAccuracy = accuracy;
	}

	public int getBearingAccuracy() {
		return bearingAccuracy;
	}

	@Override
	public String toString() {
		return "Criteria{accuracy=" + accuracy + ", powerRequirement=" + powerRequirement
			+ ", costAllowed=" + costAllowed + ", speedRequired=" + speedRequired
			+ ", altitudeRequired=" + altitudeRequired + ", bearingRequired=" + bearingRequired
			+ ", horizontalAccuracy=" + horizontalAccuracy + ", verticalAccuracy=" + verticalAccuracy
			+ ", speedAccuracy=" + speedAccuracy + ", bearingAccuracy=" + bearingAccuracy + "}";
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public void writeToParcel(Parcel parcel, int flags) {
		parcel.writeInt(accuracy);
		parcel.writeInt(powerRequirement);
		parcel.writeInt(costAllowed ? 1 : 0);
		parcel.writeInt(speedRequired ? 1 : 0);
		parcel.writeInt(altitudeRequired ? 1 : 0);
		parcel.writeInt(bearingRequired ? 1 : 0);
		parcel.writeInt(horizontalAccuracy);
		parcel.writeInt(verticalAccuracy);
		parcel.writeInt(speedAccuracy);
		parcel.writeInt(bearingAccuracy);
	}

	public static final Parcelable.Creator<Criteria> CREATOR =
		new Parcelable.Creator<Criteria>() {
			public Criteria createFromParcel(Parcel in) {
				return new Criteria(in);
			}

			public Criteria[] newArray(int size) {
				return new Criteria[size];
			}
		};
}
