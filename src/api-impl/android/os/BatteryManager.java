package android.os;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/* Battery readings from the host sysfs power supply
 * (/sys/class/power_supply/BAT*), which is the same source
 * UPower and desktop tools read. Property ids follow the
 * Android contract: values are read live, and unsupported
 * readings return the documented MIN_VALUE sentinels
 * instead of invented numbers (desktops with no battery
 * therefore report every property as unsupported). */
public class BatteryManager {

	public static final int BATTERY_STATUS_UNKNOWN = 1;
	public static final int BATTERY_STATUS_CHARGING = 2;
	public static final int BATTERY_STATUS_DISCHARGING = 3;
	public static final int BATTERY_STATUS_NOT_CHARGING = 4;
	public static final int BATTERY_STATUS_FULL = 5;

	public static final int BATTERY_HEALTH_UNKNOWN = 1;
	public static final int BATTERY_HEALTH_GOOD = 2;
	public static final int BATTERY_HEALTH_OVERHEAT = 3;
	public static final int BATTERY_HEALTH_DEAD = 4;
	public static final int BATTERY_HEALTH_OVER_VOLTAGE = 5;
	public static final int BATTERY_HEALTH_UNSPECIFIED_FAILURE = 6;
	public static final int BATTERY_HEALTH_COLD = 7;

	public static final int BATTERY_PLUGGED_AC = 1;
	public static final int BATTERY_PLUGGED_USB = 2;
	public static final int BATTERY_PLUGGED_WIRELESS = 4;
	public static final int BATTERY_PLUGGED_DOCK = 8;

	public static final int BATTERY_PROPERTY_CHARGE_COUNTER = 1;
	public static final int BATTERY_PROPERTY_CURRENT_NOW = 2;
	public static final int BATTERY_PROPERTY_CURRENT_AVERAGE = 3;
	public static final int BATTERY_PROPERTY_CAPACITY = 4;
	public static final int BATTERY_PROPERTY_ENERGY_COUNTER = 5;
	public static final int BATTERY_PROPERTY_STATUS = 6;

	public static final int BATTERY_CAPACITY_LEVEL_UNSUPPORTED = -1;
	public static final int BATTERY_CAPACITY_LEVEL_UNKNOWN = 0;
	public static final int BATTERY_CAPACITY_LEVEL_CRITICAL = 1;
	public static final int BATTERY_CAPACITY_LEVEL_LOW = 2;
	public static final int BATTERY_CAPACITY_LEVEL_NORMAL = 3;
	public static final int BATTERY_CAPACITY_LEVEL_HIGH = 4;
	public static final int BATTERY_CAPACITY_LEVEL_FULL = 5;

	public static final String ACTION_CHARGING = "android.os.action.CHARGING";
	public static final String ACTION_DISCHARGING = "android.os.action.DISCHARGING";

	public static final String EXTRA_STATUS = "status";
	public static final String EXTRA_HEALTH = "health";
	public static final String EXTRA_PRESENT = "present";
	public static final String EXTRA_LEVEL = "level";
	public static final String EXTRA_SCALE = "scale";
	public static final String EXTRA_ICON_SMALL = "icon-small";
	public static final String EXTRA_PLUGGED = "plugged";
	public static final String EXTRA_VOLTAGE = "voltage";
	public static final String EXTRA_TEMPERATURE = "temperature";
	public static final String EXTRA_TECHNOLOGY = "technology";
	public static final String EXTRA_BATTERY_LOW = "battery_low";
	public static final String EXTRA_CAPACITY_LEVEL = "android.os.extra.CAPACITY_LEVEL";
	public static final String EXTRA_CHARGING_STATUS = "android.os.extra.CHARGING_STATUS";
	public static final String EXTRA_CYCLE_COUNT = "android.os.extra.CYCLE_COUNT";

	private static final String POWER_SUPPLY_DIR = "/sys/class/power_supply";

	static boolean hasBattery() {
		return findBatteryDir() != null;
	}

	static String readBatteryString(String fileName) {
		File dir = findBatteryDir();
		if (dir == null)
			return null;
		return readTrimmed(new File(dir, fileName));
	}

	static long readBatteryLong(String fileName, long defaultValue) {
		String value = readBatteryString(fileName);
		if (value == null)
			return defaultValue;
		try {
			return Long.parseLong(value);
		} catch (NumberFormatException e) {
			return defaultValue;
		}
	}

	private static File findBatteryDir() {
		File root = new File(POWER_SUPPLY_DIR);
		File[] entries = root.listFiles();
		if (entries == null)
			return null;
		for (File entry : entries) {
			if (!entry.getName().startsWith("BAT"))
				continue;
			String type = readTrimmed(new File(entry, "type"));
			if ("Battery".equals(type))
				return entry;
		}
		return null;
	}

	private static String readTrimmed(File file) {
		try {
			String content = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
			return content.trim();
		} catch (IOException e) {
			return null;
		}
	}

	private int batteryStatusProperty() {
		String status = readBatteryString("status");
		if (status == null)
			return hasBattery() ? BATTERY_STATUS_UNKNOWN : Integer.MIN_VALUE;
		switch (status) {
			case "Charging":
				return BATTERY_STATUS_CHARGING;
			case "Discharging":
				return BATTERY_STATUS_DISCHARGING;
			case "Full":
				return BATTERY_STATUS_FULL;
			case "Not charging":
				return BATTERY_STATUS_NOT_CHARGING;
			default:
				return BATTERY_STATUS_UNKNOWN;
		}
	}

	public long getLongProperty(int id) {
		switch (id) {
			case BATTERY_PROPERTY_STATUS:
				return batteryStatusProperty();
			case BATTERY_PROPERTY_CAPACITY:
				return readBatteryLong("capacity", Long.MIN_VALUE);
			case BATTERY_PROPERTY_CHARGE_COUNTER:
				// charge_now is already in microamp-hours.
				return readBatteryLong("charge_now", Long.MIN_VALUE);
			case BATTERY_PROPERTY_ENERGY_COUNTER:
				// energy_now is already in microwatt-hours;
				// batteries without it report unsupported.
				return readBatteryLong("energy_now", Long.MIN_VALUE);
			case BATTERY_PROPERTY_CURRENT_NOW: {
				long current = readBatteryLong("current_now", Long.MIN_VALUE);
				if (current == Long.MIN_VALUE)
					return current;
				// sysfs reports magnitude only; sign it so
				// positive means discharging.
				return "Charging".equals(readBatteryString("status")) ? -current : current;
			}
			case BATTERY_PROPERTY_CURRENT_AVERAGE:
				// There is no averaging window behind this
				// reading, so it stays unsupported rather
				// than passing the instant value off as an
				// average.
				return Long.MIN_VALUE;
			default:
				return Long.MIN_VALUE;
		}
	}

	public int getIntProperty(int id) {
		long value = getLongProperty(id);
		if (value == Long.MIN_VALUE)
			return Integer.MIN_VALUE;
		if (value > Integer.MAX_VALUE)
			return Integer.MAX_VALUE;
		if (value < Integer.MIN_VALUE)
			return Integer.MIN_VALUE;
		return (int)value;
	}

	public boolean isCharging() {
		int status = batteryStatusProperty();
		return status == BATTERY_STATUS_CHARGING || status == BATTERY_STATUS_FULL;
	}

	public long computeChargeTimeRemaining() {
		String status = readBatteryString("status");
		if ("Full".equals(status))
			return 0;
		if (!"Charging".equals(status))
			return -1;
		long chargeFull = readBatteryLong("charge_full", -1);
		long chargeNow = readBatteryLong("charge_now", -1);
		long currentNow = readBatteryLong("current_now", -1);
		if (chargeFull <= 0 || chargeNow < 0 || currentNow <= 0)
			return -1;
		long remainingMicroAh = chargeFull - chargeNow;
		if (remainingMicroAh <= 0)
			return 0;
		// microamp-hours over microamps is hours; the
		// factor converts hours to milliseconds.
		return remainingMicroAh * 3600000L / currentNow;
	}
}
