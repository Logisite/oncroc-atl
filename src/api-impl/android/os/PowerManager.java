package android.os;

import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/* Power service over the host logind session. Wake locks
 * become real systemd inhibitors (idle for screen levels,
 * sleep for partial), so a held lock has the same effect
 * on this desktop that it has on Android: the machine is
 * kept awake. Android-only regimes with no desktop
 * counterpart (Doze idle modes, low power standby, battery
 * optimization kills) report their truthful desktop
 * equivalent, which is that they do not exist here. */
public final class PowerManager {

	public static final int PARTIAL_WAKE_LOCK = 1;
	public static final int SCREEN_DIM_WAKE_LOCK = 6;
	public static final int SCREEN_BRIGHT_WAKE_LOCK = 10;
	public static final int FULL_WAKE_LOCK = 26;
	public static final int PROXIMITY_SCREEN_OFF_WAKE_LOCK = 32;

	public static final int ACQUIRE_CAUSES_WAKEUP = 268435456;
	public static final int ON_AFTER_RELEASE = 536870912;
	public static final int RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY = 1;

	public static final int THERMAL_STATUS_NONE = 0;
	public static final int THERMAL_STATUS_LIGHT = 1;
	public static final int THERMAL_STATUS_MODERATE = 2;
	public static final int THERMAL_STATUS_SEVERE = 3;
	public static final int THERMAL_STATUS_CRITICAL = 4;
	public static final int THERMAL_STATUS_EMERGENCY = 5;
	public static final int THERMAL_STATUS_SHUTDOWN = 6;

	public static final int LOCATION_MODE_NO_CHANGE = 0;
	public static final int LOCATION_MODE_GPS_DISABLED_WHEN_SCREEN_OFF = 1;
	public static final int LOCATION_MODE_ALL_DISABLED_WHEN_SCREEN_OFF = 2;
	public static final int LOCATION_MODE_FOREGROUND_ONLY = 3;
	public static final int LOCATION_MODE_THROTTLE_REQUESTS_WHEN_SCREEN_OFF = 4;

	public static final int LOW_POWER_STANDBY_ALLOWED_REASON_VOICE_INTERACTION = 1;
	public static final int LOW_POWER_STANDBY_ALLOWED_REASON_TEMP_POWER_SAVE_ALLOWLIST = 2;
	public static final int LOW_POWER_STANDBY_ALLOWED_REASON_ONGOING_CALL = 4;

	public static final String ACTION_POWER_SAVE_MODE_CHANGED = "android.os.action.POWER_SAVE_MODE_CHANGED";
	public static final String ACTION_DEVICE_IDLE_MODE_CHANGED = "android.os.action.DEVICE_IDLE_MODE_CHANGED";
	public static final String ACTION_DEVICE_LIGHT_IDLE_MODE_CHANGED = "android.os.action.LIGHT_DEVICE_IDLE_MODE_CHANGED";
	public static final String ACTION_LOW_POWER_STANDBY_ENABLED_CHANGED = "android.os.action.LOW_POWER_STANDBY_ENABLED_CHANGED";
	public static final String ACTION_LOW_POWER_STANDBY_POLICY_CHANGED = "android.os.action.LOW_POWER_STANDBY_POLICY_CHANGED";
	public static final String FEATURE_WAKE_ON_LAN_IN_LOW_POWER_STANDBY = "com.android.lowpowerstandby.WAKE_ON_LAN";

	private static final ScheduledExecutorService TIMEOUT_EXECUTOR =
		Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
			public Thread newThread(Runnable runnable) {
				Thread thread = new Thread(runnable, "oncroc-wakelock-timeout");
				thread.setDaemon(true);
				return thread;
			}
		});

	public interface WakeLockStateListener {
		void onStateChanged(boolean isHeld);
	}

	public final class WakeLock {
		private final int levelAndFlags;
		private final int baseLevel;
		private final String tag;
		private boolean referenceCounted = true;
		private int count;
		private boolean held;
		private int inhibitFd = -1;
		private int timeoutGeneration;
		private WorkSource workSource;
		private WakeLockStateListener stateListener;
		private java.util.concurrent.Executor stateListenerExecutor;

		WakeLock(int levelAndFlags, String tag) {
			this.levelAndFlags = levelAndFlags;
			this.baseLevel = levelAndFlags & ~(ACQUIRE_CAUSES_WAKEUP | ON_AFTER_RELEASE);
			this.tag = tag != null ? tag : "WakeLock";
		}

		public void setReferenceCounted(boolean referenceCounted) {
			synchronized (this) {
				this.referenceCounted = referenceCounted;
			}
		}

		public void setWorkSource(WorkSource workSource) {
			// Attribution only; the inhibitor itself is
			// charged to this process either way.
			synchronized (this) {
				this.workSource = workSource;
			}
		}

		public void setStateListener(java.util.concurrent.Executor executor, WakeLockStateListener listener) {
			synchronized (this) {
				this.stateListenerExecutor = executor;
				this.stateListener = listener;
			}
		}

		public void acquire() {
			synchronized (this) {
				acquireLocked();
			}
		}

		public void acquire(long timeout) {
			synchronized (this) {
				acquireLocked();
				if (timeout > 0) {
					final int generation = ++timeoutGeneration;
					TIMEOUT_EXECUTOR.schedule(new Runnable() {
						public void run() {
							synchronized (WakeLock.this) {
								if (timeoutGeneration == generation)
									releaseLocked();
							}
						}
					}, timeout, TimeUnit.MILLISECONDS);
				}
			}
		}

		private void acquireLocked() {
			if (referenceCounted) {
				count++;
			} else if (held) {
				return;
			}
			if (held)
				return;
			held = true;
			startInhibitorLocked();
			notifyStateLocked(true);
		}

		public void release() {
			synchronized (this) {
				releaseLocked();
			}
		}

		public void release(int flags) {
			release();
		}

		private void releaseLocked() {
			if (!held) {
				System.out.println("PowerManager: WakeLock under-locked: " + tag);
				return;
			}
			if (referenceCounted) {
				count--;
				if (count > 0)
					return;
				count = 0;
			}
			held = false;
			timeoutGeneration++;
			stopInhibitorLocked();
			notifyStateLocked(false);
		}

		// The compositor owns the screens on this desktop,
		// so screen wakeup requests cannot be honored here;
		// the inhibitor still keeps the machine awake.
		private void startInhibitorLocked() {
			if ((levelAndFlags & ACQUIRE_CAUSES_WAKEUP) != 0)
				System.out.println("PowerManager: ACQUIRE_CAUSES_WAKEUP unsupported (" + tag + ")");
			if (baseLevel == PROXIMITY_SCREEN_OFF_WAKE_LOCK) {
				System.out.println("PowerManager: proximity wake lock unsupported (" + tag + ")");
				return;
			}
			String what = baseLevel == PARTIAL_WAKE_LOCK ? "sleep" : "idle:sleep";
			inhibitFd = nativeInhibit(what, "oncroc-atl", tag);
			if (inhibitFd < 0)
				System.out.println("PowerManager: no logind inhibitor available (" + tag + ")");
		}

		private void stopInhibitorLocked() {
			if (inhibitFd >= 0) {
				nativeCloseInhibitFd(inhibitFd);
				inhibitFd = -1;
			}
		}

		private void notifyStateLocked(final boolean isHeld) {
			final WakeLockStateListener listener = stateListener;
			java.util.concurrent.Executor executor = stateListenerExecutor;
			if (listener == null)
				return;
			Runnable notify = new Runnable() {
				public void run() {
					try {
						listener.onStateChanged(isHeld);
					} catch (Throwable t) {
						System.out.println("PowerManager: wake lock listener threw: " + t);
					}
				}
			};
			if (executor != null)
				executor.execute(notify);
			else
				notify.run();
		}

		public boolean isHeld() {
			synchronized (this) {
				return held;
			}
		}

		@Override
		public String toString() {
			synchronized (this) {
				return "WakeLock{" + tag + " level=" + baseLevel + " held=" + held
					+ " refcounted=" + referenceCounted + " count=" + count + "}";
			}
		}

		@Override
		protected void finalize() throws Throwable {
			try {
				synchronized (this) {
					if (held)
						releaseLocked();
				}
			} finally {
				super.finalize();
			}
		}
	}

	public WakeLock newWakeLock(int levelAndFlags, String tag) {
		int baseLevel = levelAndFlags & ~(ACQUIRE_CAUSES_WAKEUP | ON_AFTER_RELEASE);
		if (!isWakeLockLevelSupported(levelAndFlags))
			throw new IllegalArgumentException("Unsupported wake lock level: " + baseLevel);
		return new WakeLock(levelAndFlags, tag);
	}

	public WakeLock newWakeLock(String tag) {
		return newWakeLock(PARTIAL_WAKE_LOCK, tag);
	}

	public boolean isWakeLockLevelSupported(int level) {
		int baseLevel = level & ~(ACQUIRE_CAUSES_WAKEUP | ON_AFTER_RELEASE);
		return baseLevel == PARTIAL_WAKE_LOCK
			|| baseLevel == SCREEN_DIM_WAKE_LOCK
			|| baseLevel == SCREEN_BRIGHT_WAKE_LOCK
			|| baseLevel == FULL_WAKE_LOCK
			|| baseLevel == PROXIMITY_SCREEN_OFF_WAKE_LOCK;
	}

	// Requires the signature-level DEVICE_POWER permission
	// on Android, which no app here can hold, so this is
	// the same SecurityException a normal app gets there.
	public void goToSleep(long time) {
		throw new SecurityException("goToSleep requires DEVICE_POWER permission");
	}

	// Requires the signature-level REBOOT permission on
	// Android, which no app here can hold.
	public void reboot(String reason) {
		throw new SecurityException("reboot requires REBOOT permission");
	}

	public boolean isPowerSaveMode() {
		// There is no Android-style power save regime on
		// this desktop: apps are never restricted this way.
		return false;
	}

	public boolean isDeviceIdleMode() {
		return false;
	}

	public boolean isDeviceLightIdleMode() {
		return false;
	}

	public boolean isLowPowerStandbyEnabled() {
		return false;
	}

	public boolean isExemptFromLowPowerStandby() {
		return false;
	}

	public boolean isAllowedInLowPowerStandby(int reason) {
		return false;
	}

	public boolean isAllowedInLowPowerStandby(String packageName) {
		return false;
	}

	public boolean isIgnoringBatteryOptimizations(String packageName) {
		// Nothing here kills apps for battery reasons, so
		// there is nothing for an app to be exempt from.
		return true;
	}

	public boolean isInteractive() {
		// The logind session IdleHint reflects display
		// blanking and lock state on this desktop.
		return nativeGetSessionIdleHint() != 1;
	}

	public boolean isScreenOn() {
		return isInteractive();
	}

	public int getLocationPowerSaveMode() {
		// Location is not throttled by power save states
		// on this desktop.
		return LOCATION_MODE_NO_CHANGE;
	}

	public boolean isSustainedPerformanceModeSupported() {
		return false;
	}

	public boolean isRebootingUserspaceSupported() {
		return false;
	}

	public boolean isBatteryDischargePredictionPersonalized() {
		return false;
	}

	public Duration getBatteryDischargePrediction() {
		String status = BatteryManager.readBatteryString("status");
		long chargeNow = BatteryManager.readBatteryLong("charge_now", -1);
		long currentNow = BatteryManager.readBatteryLong("current_now", -1);
		if (!"Discharging".equals(status) || chargeNow <= 0 || currentNow <= 0)
			return null;
		return Duration.ofSeconds(chargeNow * 3600 / currentNow);
	}

	private static native int nativeInhibit(String what, String who, String why);

	private static native void nativeCloseInhibitFd(int fd);

	// Returns 0 when the session is active, 1 when idle,
	// and -1 when the hint cannot be read.
	private static native int nativeGetSessionIdleHint();
}
