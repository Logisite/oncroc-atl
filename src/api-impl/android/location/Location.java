package android.location;

import android.annotation.FloatRange;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.SystemClock;
import android.util.Printer;

public class Location implements Parcelable {

	public static final int FORMAT_DEGREES = 0;
	public static final int FORMAT_MINUTES = 1;
	public static final int FORMAT_SECONDS = 2;

	private double latitude;
	private double longitude;
	private double altitude;
	private double accuracy;
	private double speed;
	private double bearing;
	private long timestamp;
	private String provider;
	private float speedAccuracy;
	private boolean hasSpeedAccuracy;
	private float bearingAccuracy;
	private boolean hasBearingAccuracy;
	private float verticalAccuracy;
	private boolean hasVerticalAccuracy;
	private double mslAltitude;
	private boolean hasMslAltitude;
	private float mslAltitudeAccuracy;
	private boolean hasMslAltitudeAccuracy;
	private long elapsedRealtimeNanos;
	private double elapsedRealtimeUncertaintyNanos;
	private boolean hasElapsedRealtimeUncertaintyNanos;
	private Bundle extras;
	private int satellites;
	private boolean hasSatellites;
	private boolean mock;
	private boolean latSet;
	private boolean lonSet;

	public Location(String provider) {
		this.provider = provider;
		elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos();
	}

	public Location(Location location) {
		reset(location);
	}

	/* for internal use */
	public Location(double latitude,
	                double longitude,
	                double altitude,
	                double accuracy,
	                double speed,
	                double bearing,
	                long timestamp) {
		this.latitude = latitude;
		this.longitude = longitude;
		this.altitude = altitude;
		this.accuracy = accuracy;
		this.speed = speed;
		this.bearing = bearing;
		this.timestamp = timestamp;
		latSet = true;
		lonSet = true;
		elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos();
	}

	public double getLatitude() {
		return latitude;
	}

	public void setLatitude(double latitude) {
		this.latitude = latitude;
		latSet = true;
	}

	public double getLongitude() {
		return longitude;
	}

	public void setLongitude(double longitude) {
		this.longitude = longitude;
		lonSet = true;
	}

	public boolean hasAltitude() {
		return altitude != -Double.MAX_VALUE;
	}

	public double getAltitude() {
		return altitude;
	}

	public boolean hasAccuracy() {
		return true;
	}

	public float getAccuracy() {
		return (float)accuracy;
	}

	public void setAccuracy(float accuracy) {
		this.accuracy = accuracy;
	}

	public boolean hasSpeed() {
		return speed != -1;
	}

	public float getSpeed() {
		return (float)speed;
	}

	public boolean hasBearing() {
		return bearing != -1;
	}

	public float getBearing() {
		return (float)bearing;
	}

	public long getTime() {
		return timestamp;
	}

	public String getProvider() {
		return provider;
	}

	public void setProvider(String provider) {
		this.provider = provider;
	}

	public void setTime(long time) {
		timestamp = time;
	}

	public void setSpeed(float speed) {
		this.speed = speed;
	}

	public void setBearing(float bearing) {
		this.bearing = bearing;
	}

	public void setAltitude(double altitude) {
		this.altitude = altitude;
	}

	public boolean isComplete() {
		return latSet && lonSet;
	}

	public boolean isMock() {
		return mock;
	}

	public boolean isFromMockProvider() {
		return mock;
	}

	void setMock(boolean mock) {
		this.mock = mock;
	}

	public void removeAltitude() {
		altitude = -Double.MAX_VALUE;
	}

	public void removeAccuracy() {
		accuracy = -1;
	}

	public void removeSpeed() {
		speed = -1;
	}

	public void removeBearing() {
		bearing = -1;
	}

	public float getSpeedAccuracyMetersPerSecond() {
		return speedAccuracy;
	}

	public boolean hasSpeedAccuracy() {
		return hasSpeedAccuracy;
	}

	public void setSpeedAccuracyMetersPerSecond(float accuracy) {
		speedAccuracy = accuracy;
		hasSpeedAccuracy = true;
	}

	public void removeSpeedAccuracy() {
		hasSpeedAccuracy = false;
		speedAccuracy = 0;
	}

	public float getBearingAccuracyDegrees() {
		return bearingAccuracy;
	}

	public boolean hasBearingAccuracy() {
		return hasBearingAccuracy;
	}

	public void setBearingAccuracyDegrees(float accuracy) {
		bearingAccuracy = accuracy;
		hasBearingAccuracy = true;
	}

	public void removeBearingAccuracy() {
		hasBearingAccuracy = false;
		bearingAccuracy = 0;
	}

	public float getVerticalAccuracyMeters() {
		return verticalAccuracy;
	}

	public boolean hasVerticalAccuracy() {
		return hasVerticalAccuracy;
	}

	public void setVerticalAccuracyMeters(float accuracy) {
		verticalAccuracy = accuracy;
		hasVerticalAccuracy = true;
	}

	public void removeVerticalAccuracy() {
		hasVerticalAccuracy = false;
		verticalAccuracy = 0;
	}

	public double getMslAltitudeMeters() {
		return mslAltitude;
	}

	public boolean hasMslAltitude() {
		return hasMslAltitude;
	}

	public void setMslAltitudeMeters(double altitude) {
		mslAltitude = altitude;
		hasMslAltitude = true;
	}

	public void removeMslAltitude() {
		hasMslAltitude = false;
		mslAltitude = 0;
	}

	public float getMslAltitudeAccuracyMeters() {
		return mslAltitudeAccuracy;
	}

	public boolean hasMslAltitudeAccuracy() {
		return hasMslAltitudeAccuracy;
	}

	public void setMslAltitudeAccuracyMeters(float accuracy) {
		mslAltitudeAccuracy = accuracy;
		hasMslAltitudeAccuracy = true;
	}

	public void removeMslAltitudeAccuracy() {
		hasMslAltitudeAccuracy = false;
		mslAltitudeAccuracy = 0;
	}

	public long getElapsedRealtimeNanos() {
		return elapsedRealtimeNanos;
	}

	public void setElapsedRealtimeNanos(long elapsedRealtimeNanos) {
		this.elapsedRealtimeNanos = elapsedRealtimeNanos;
	}

	public long getElapsedRealtimeMillis() {
		return elapsedRealtimeNanos / 1000000L;
	}

	public long getElapsedRealtimeAgeMillis() {
		return getElapsedRealtimeAgeMillis(SystemClock.elapsedRealtimeNanos());
	}

	public long getElapsedRealtimeAgeMillis(long currentElapsedRealtimeNanos) {
		return (currentElapsedRealtimeNanos - elapsedRealtimeNanos) / 1000000L;
	}

	public double getElapsedRealtimeUncertaintyNanos() {
		return elapsedRealtimeUncertaintyNanos;
	}

	public boolean hasElapsedRealtimeUncertaintyNanos() {
		return hasElapsedRealtimeUncertaintyNanos;
	}

	public void setElapsedRealtimeUncertaintyNanos(double uncertaintyNanos) {
		elapsedRealtimeUncertaintyNanos = uncertaintyNanos;
		hasElapsedRealtimeUncertaintyNanos = true;
	}

	public void removeElapsedRealtimeUncertaintyNanos() {
		hasElapsedRealtimeUncertaintyNanos = false;
		elapsedRealtimeUncertaintyNanos = 0;
	}

	public Bundle getExtras() {
		if (extras == null)
			extras = new Bundle();
		return extras;
	}

	public void setExtras(Bundle extras) {
		this.extras = extras;
	}

	public int getSatellites() {
		return satellites;
	}

	public boolean hasSatellites() {
		return hasSatellites;
	}

	void setSatellites(int satellites) {
		this.satellites = satellites;
		hasSatellites = true;
	}

	public void reset(Location location) {
		latitude = location.latitude;
		longitude = location.longitude;
		altitude = location.altitude;
		accuracy = location.accuracy;
		speed = location.speed;
		bearing = location.bearing;
		timestamp = location.timestamp;
		provider = location.provider;
		speedAccuracy = location.speedAccuracy;
		hasSpeedAccuracy = location.hasSpeedAccuracy;
		bearingAccuracy = location.bearingAccuracy;
		hasBearingAccuracy = location.hasBearingAccuracy;
		verticalAccuracy = location.verticalAccuracy;
		hasVerticalAccuracy = location.hasVerticalAccuracy;
		mslAltitude = location.mslAltitude;
		hasMslAltitude = location.hasMslAltitude;
		mslAltitudeAccuracy = location.mslAltitudeAccuracy;
		hasMslAltitudeAccuracy = location.hasMslAltitudeAccuracy;
		elapsedRealtimeNanos = location.elapsedRealtimeNanos;
		elapsedRealtimeUncertaintyNanos = location.elapsedRealtimeUncertaintyNanos;
		hasElapsedRealtimeUncertaintyNanos = location.hasElapsedRealtimeUncertaintyNanos;
		extras = location.extras;
		satellites = location.satellites;
		hasSatellites = location.hasSatellites;
		mock = location.mock;
		latSet = location.latSet;
		lonSet = location.lonSet;
	}

	public float distanceTo(Location destLocation) {
		float[] results = new float[1];
		distanceBetween(latitude, longitude, destLocation.latitude, destLocation.longitude, results);
		return results[0];
	}

	public float bearingTo(Location destLocation) {
		float[] results = new float[2];
		distanceBetween(latitude, longitude, destLocation.latitude, destLocation.longitude, results);
		return results[1];
	}

	public static String convert(double coordinate, int outputType) {
		if (coordinate < 0) {
			return "-" + convert(Math.abs(coordinate), outputType);
		}
		final String[] symbol = {"\u00b0", "\u2032", "\u2033"};
		if (outputType < FORMAT_DEGREES || outputType > FORMAT_SECONDS)
			throw new IllegalArgumentException("outputType is not one of FORMAT_DEGREES, FORMAT_MINUTES or FORMAT_SECONDS");
		int degrees = (int) Math.floor(coordinate);
		double minutesDecimal = (coordinate - degrees) * 60.0;
		int minutes = (int) Math.floor(minutesDecimal);
		double seconds = (minutesDecimal - minutes) * 60.0;
		StringBuilder builder = new StringBuilder();
		builder.append(degrees).append(symbol[0]);
		if (outputType >= FORMAT_MINUTES) {
			builder.append(minutes).append(symbol[1]);
			if (outputType >= FORMAT_SECONDS) {
				long secondsRounded = Math.round(seconds * 1000.0);
				builder.append(secondsRounded / 1000).append('.');
				long millis = secondsRounded % 1000;
				if (millis < 100)
					builder.append('0');
				if (millis < 10)
					builder.append('0');
				builder.append(millis).append(symbol[2]);
			}
		}
		return builder.toString();
	}

	public static double convert(String coordinate) {
		if (coordinate == null || coordinate.isEmpty())
			throw new IllegalArgumentException("coordinate is empty");
		boolean negative = coordinate.startsWith("-");
		String value = negative ? coordinate.substring(1) : coordinate;
		double result = 0;
		int degreeEnd = value.indexOf('\u00b0');
		int minuteEnd = value.indexOf('\u2032');
		int secondEnd = value.indexOf('\u2033');
		try {
			if (secondEnd > 0) {
				double seconds = Double.parseDouble(value.substring(minuteEnd + 1, secondEnd));
				result += seconds / 3600.0;
			}
			if (minuteEnd > 0) {
				double minutes = Double.parseDouble(value.substring(degreeEnd + 1, minuteEnd));
				result += minutes / 60.0;
			}
			if (degreeEnd > 0) {
				result += Double.parseDouble(value.substring(0, degreeEnd));
			} else if (minuteEnd < 0 && secondEnd < 0) {
				result = Double.parseDouble(value);
			}
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("convert: invalid coordinate", e);
		}
		return negative ? -result : result;
	}

	public void dump(Printer printer, String prefix) {
		if (printer == null)
			return;
		printer.println(prefix + this);
		printer.println(prefix + "  Provider: " + provider);
		printer.println(prefix + "  Time: " + timestamp + " Elapsed: " + elapsedRealtimeNanos);
		if (hasAccuracy())
			printer.println(prefix + "  Accuracy: " + accuracy);
	}

	@Override
	public boolean equals(Object other) {
		if (this == other)
			return true;
		if (!(other instanceof Location))
			return false;
		Location that = (Location) other;
		if (timestamp != that.timestamp)
			return false;
		if (provider == null ? that.provider != null : !provider.equals(that.provider))
			return false;
		return latitude == that.latitude && longitude == that.longitude;
	}

	@Override
	public int hashCode() {
		int result = provider != null ? provider.hashCode() : 0;
		result = result * 31 + (int) (timestamp ^ (timestamp >>> 32));
		long bits = Double.doubleToLongBits(latitude);
		result = result * 31 + (int) (bits ^ (bits >>> 32));
		bits = Double.doubleToLongBits(longitude);
		return result * 31 + (int) (bits ^ (bits >>> 32));
	}

	@Override
	public String toString() {
		StringBuilder builder = new StringBuilder("Location[");
		builder.append(provider != null ? provider : "no provider");
		builder.append(' ').append(latitude).append(',').append(longitude);
		if (hasAltitude())
			builder.append(" alt=").append(altitude);
		if (hasAccuracy())
			builder.append(" acc=").append(accuracy);
		if (hasSpeed())
			builder.append(" spd=").append(speed);
		if (hasBearing())
			builder.append(" brg=").append(bearing);
		builder.append(" t=").append(timestamp);
		builder.append(']');
		return builder.toString();
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public void writeToParcel(Parcel parcel, int flags) {
		parcel.writeString(provider);
		parcel.writeDouble(latitude);
		parcel.writeDouble(longitude);
		parcel.writeDouble(altitude);
		parcel.writeDouble(accuracy);
		parcel.writeDouble(speed);
		parcel.writeDouble(bearing);
		parcel.writeLong(timestamp);
		parcel.writeLong(elapsedRealtimeNanos);
		parcel.writeFloat(speedAccuracy);
		parcel.writeInt(hasSpeedAccuracy ? 1 : 0);
		parcel.writeFloat(bearingAccuracy);
		parcel.writeInt(hasBearingAccuracy ? 1 : 0);
		parcel.writeFloat(verticalAccuracy);
		parcel.writeInt(hasVerticalAccuracy ? 1 : 0);
		parcel.writeDouble(mslAltitude);
		parcel.writeInt(hasMslAltitude ? 1 : 0);
		parcel.writeFloat(mslAltitudeAccuracy);
		parcel.writeInt(hasMslAltitudeAccuracy ? 1 : 0);
		parcel.writeDouble(elapsedRealtimeUncertaintyNanos);
		parcel.writeInt(hasElapsedRealtimeUncertaintyNanos ? 1 : 0);
		parcel.writeInt(satellites);
		parcel.writeInt(hasSatellites ? 1 : 0);
		parcel.writeInt(mock ? 1 : 0);
		parcel.writeInt(latSet ? 1 : 0);
		parcel.writeInt(lonSet ? 1 : 0);
		try {
			parcel.writeBundle(extras);
		} catch (Exception ignored) {
		}
	}

	private void readFromParcel(Parcel in) {
		provider = in.readString();
		latitude = in.readDouble();
		longitude = in.readDouble();
		altitude = in.readDouble();
		accuracy = in.readDouble();
		speed = in.readDouble();
		bearing = in.readDouble();
		timestamp = in.readLong();
		elapsedRealtimeNanos = in.readLong();
		speedAccuracy = in.readFloat();
		hasSpeedAccuracy = in.readInt() != 0;
		bearingAccuracy = in.readFloat();
		hasBearingAccuracy = in.readInt() != 0;
		verticalAccuracy = in.readFloat();
		hasVerticalAccuracy = in.readInt() != 0;
		mslAltitude = in.readDouble();
		hasMslAltitude = in.readInt() != 0;
		mslAltitudeAccuracy = in.readFloat();
		hasMslAltitudeAccuracy = in.readInt() != 0;
		elapsedRealtimeUncertaintyNanos = in.readDouble();
		hasElapsedRealtimeUncertaintyNanos = in.readInt() != 0;
		satellites = in.readInt();
		hasSatellites = in.readInt() != 0;
		mock = in.readInt() != 0;
		latSet = in.readInt() != 0;
		lonSet = in.readInt() != 0;
		try {
			extras = in.readBundle();
		} catch (Exception ignored) {
		}
	}

	public static final Parcelable.Creator<Location> CREATOR =
		new Parcelable.Creator<Location>() {
			public Location createFromParcel(Parcel in) {
				Location location = new Location((String) null);
				location.readFromParcel(in);
				return location;
			}

			public Location[] newArray(int size) {
				return new Location[size];
			}
		};

	/* Copyright (C) 2007 The Android Open Source Project */
	private static void computeDistanceAndBearing(double lat1, double lon1,
	                                              double lat2, double lon2, BearingDistanceCache results) {
		// Based on http://www.ngs.noaa.gov/PUBS_LIB/inverse.pdf
		// using the "Inverse Formula" (section 4)

		// Convert lat/long to radians
		lat1 *= Math.PI / 180.0;
		lat2 *= Math.PI / 180.0;
		lon1 *= Math.PI / 180.0;
		lon2 *= Math.PI / 180.0;

		double a = 6378137.0;    // WGS84 major axis
		double b = 6356752.3142; // WGS84 semi-major axis
		double f = (a - b) / a;
		double aSqMinusBSqOverBSq = (a * a - b * b) / (b * b);

		double l = lon2 - lon1;
		double aA = 0.0;
		double u1 = Math.atan((1.0 - f) * Math.tan(lat1));
		double u2 = Math.atan((1.0 - f) * Math.tan(lat2));

		double cosU1 = Math.cos(u1);
		double cosU2 = Math.cos(u2);
		double sinU1 = Math.sin(u1);
		double sinU2 = Math.sin(u2);
		double cosU1cosU2 = cosU1 * cosU2;
		double sinU1sinU2 = sinU1 * sinU2;

		double sigma = 0.0;
		double deltaSigma = 0.0;
		double cosSqAlpha;
		double cos2SM;
		double cosSigma;
		double sinSigma;
		double cosLambda = 0.0;
		double sinLambda = 0.0;

		double lambda = l; // initial guess
		for (int iter = 0; iter < 20; iter++) {
			double lambdaOrig = lambda;
			cosLambda = Math.cos(lambda);
			sinLambda = Math.sin(lambda);
			double t1 = cosU2 * sinLambda;
			double t2 = cosU1 * sinU2 - sinU1 * cosU2 * cosLambda;
			double sinSqSigma = t1 * t1 + t2 * t2;
			sinSigma = Math.sqrt(sinSqSigma);
			cosSigma = sinU1sinU2 + cosU1cosU2 * cosLambda;
			sigma = Math.atan2(sinSigma, cosSigma);
			double sinAlpha = (sinSigma == 0) ? 0.0 : cosU1cosU2 * sinLambda / sinSigma;
			cosSqAlpha = 1.0 - sinAlpha * sinAlpha;
			cos2SM = (cosSqAlpha == 0) ? 0.0 : cosSigma - 2.0 * sinU1sinU2 / cosSqAlpha;

			double uSquared = cosSqAlpha * aSqMinusBSqOverBSq;
			aA = 1 + (uSquared / 16384.0) * (4096.0 + uSquared * (-768 + uSquared * (320.0 - 175.0 * uSquared)));
			double bB = (uSquared / 1024.0) * (256.0 + uSquared * (-128.0 + uSquared * (74.0 - 47.0 * uSquared)));
			double cC = (f / 16.0) * cosSqAlpha * (4.0 + f * (4.0 - 3.0 * cosSqAlpha));
			double cos2SMSq = cos2SM * cos2SM;
			deltaSigma = bB * sinSigma * (cos2SM + (bB / 4.0) * (cosSigma * (-1.0 + 2.0 * cos2SMSq) - (bB / 6.0) * cos2SM * (-3.0 + 4.0 * sinSigma * sinSigma) * (-3.0 + 4.0 * cos2SMSq)));

			lambda = l + (1.0 - cC) * f * sinAlpha * (sigma + cC * sinSigma * (cos2SM + cC * cosSigma * (-1.0 + 2.0 * cos2SM * cos2SM)));

			double delta = (lambda - lambdaOrig) / lambda;
			if (Math.abs(delta) < 1.0e-12) {
				break;
			}
		}

		results.mDistance = (float)(b * aA * (sigma - deltaSigma));
		float initialBearing = (float)Math.atan2(cosU2 * sinLambda,
		                                         cosU1 * sinU2 - sinU1 * cosU2 * cosLambda);
		initialBearing = (float)(initialBearing * (180.0 / Math.PI));
		results.mInitialBearing = initialBearing;
		float finalBearing = (float)Math.atan2(cosU1 * sinLambda,
		                                       -sinU1 * cosU2 + cosU1 * sinU2 * cosLambda);
		finalBearing = (float)(finalBearing * (180.0 / Math.PI));
		results.mFinalBearing = finalBearing;
		results.mLat1 = lat1;
		results.mLat2 = lat2;
		results.mLon1 = lon1;
		results.mLon2 = lon2;
	}

	/**
	 * Copyright (C) 2007 The Android Open Source Project
	 *
	 * Computes the approximate distance in meters between two
	 * locations, and optionally the initial and final bearings of the
	 * shortest path between them.  Distance and bearing are defined using the
	 * WGS84 ellipsoid.
	 *
	 * <p> The computed distance is stored in results[0].  If results has length
	 * 2 or greater, the initial bearing is stored in results[1]. If results has
	 * length 3 or greater, the final bearing is stored in results[2].
	 *
	 * @param startLatitude the starting latitude
	 * @param startLongitude the starting longitude
	 * @param endLatitude the ending latitude
	 * @param endLongitude the ending longitude
	 * @param results an array of floats to hold the results
	 *
	 * @throws IllegalArgumentException if results is null or has length < 1
	 */
	public static void distanceBetween(
	    @FloatRange(from = -90.0, to = 90.0) double startLatitude,
	    @FloatRange(from = -180.0, to = 180.0) double startLongitude,
	    @FloatRange(from = -90.0, to = 90.0) double endLatitude,
	    @FloatRange(from = -180.0, to = 180.0) double endLongitude,
	    float[] results) {
		if (results == null || results.length < 1) {
			throw new IllegalArgumentException("results is null or has length < 1");
		}
		BearingDistanceCache cache = new BearingDistanceCache();
		computeDistanceAndBearing(startLatitude, startLongitude,
		                          endLatitude, endLongitude, cache);
		results[0] = cache.mDistance;
		if (results.length > 1) {
			results[1] = cache.mInitialBearing;
			if (results.length > 2) {
				results[2] = cache.mFinalBearing;
			}
		}
	}

	/* Copyright (C) 2007 The Android Open Source Project */
	private static class BearingDistanceCache {
		double mLat1 = 0.0;
		double mLon1 = 0.0;
		double mLat2 = 0.0;
		double mLon2 = 0.0;
		float mDistance = 0.0f;
		float mInitialBearing = 0.0f;
		float mFinalBearing = 0.0f;
	}
}
