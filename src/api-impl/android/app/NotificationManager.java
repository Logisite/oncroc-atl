package android.app;

import android.app.Notification.MediaStyle;
import android.atl.ATLLoadedApp;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.StatusBarNotification;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class NotificationManager {

	public static final int IMPORTANCE_NONE = 0;
	public static final int IMPORTANCE_MIN = 1;
	public static final int IMPORTANCE_LOW = 2;
	public static final int IMPORTANCE_DEFAULT = 3;
	public static final int IMPORTANCE_HIGH = 4;
	public static final int IMPORTANCE_MAX = 5;
	public static final int IMPORTANCE_UNSPECIFIED = -1000;

	public static final int INTERRUPTION_FILTER_UNKNOWN = 0;
	public static final int INTERRUPTION_FILTER_ALL = 1;
	public static final int INTERRUPTION_FILTER_PRIORITY = 2;
	public static final int INTERRUPTION_FILTER_NONE = 3;
	public static final int INTERRUPTION_FILTER_ALARMS = 4;

	public static final int AUTOMATIC_RULE_STATUS_UNKNOWN = -1;
	public static final int AUTOMATIC_RULE_STATUS_ENABLED = 1;
	public static final int AUTOMATIC_RULE_STATUS_DISABLED = 2;
	public static final int AUTOMATIC_RULE_STATUS_REMOVED = 3;
	public static final int AUTOMATIC_RULE_STATUS_ACTIVATED = 4;
	public static final int AUTOMATIC_RULE_STATUS_DEACTIVATED = 5;

	public static final int BUBBLE_PREFERENCE_NONE = 0;
	public static final int BUBBLE_PREFERENCE_ALL = 1;
	public static final int BUBBLE_PREFERENCE_SELECTED = 2;

	public static final String ACTION_APP_BLOCK_STATE_CHANGED = "android.app.action.APP_BLOCK_STATE_CHANGED";
	public static final String ACTION_AUTOMATIC_ZEN_RULE = "android.app.action.AUTOMATIC_ZEN_RULE";
	public static final String ACTION_AUTOMATIC_ZEN_RULE_STATUS_CHANGED = "android.app.action.AUTOMATIC_ZEN_RULE_STATUS_CHANGED";
	public static final String ACTION_CONSOLIDATED_NOTIFICATION_POLICY_CHANGED = "android.app.action.CONSOLIDATED_NOTIFICATION_POLICY_CHANGED";
	public static final String ACTION_INTERRUPTION_FILTER_CHANGED = "android.app.action.INTERRUPTION_FILTER_CHANGED";
	public static final String ACTION_NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED = "android.app.action.NOTIFICATION_CHANNEL_BLOCK_STATE_CHANGED";
	public static final String ACTION_NOTIFICATION_CHANNEL_GROUP_BLOCK_STATE_CHANGED = "android.app.action.NOTIFICATION_CHANNEL_GROUP_BLOCK_STATE_CHANGED";
	public static final String ACTION_NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED = "android.app.action.NOTIFICATION_POLICY_ACCESS_GRANTED_CHANGED";
	public static final String ACTION_NOTIFICATION_POLICY_CHANGED = "android.app.action.NOTIFICATION_POLICY_CHANGED";
	public static final String EXTRA_AUTOMATIC_RULE_ID = "android.app.extra.AUTOMATIC_RULE_ID";
	public static final String EXTRA_AUTOMATIC_ZEN_RULE_ID = "android.app.extra.AUTOMATIC_ZEN_RULE_ID";
	public static final String EXTRA_AUTOMATIC_ZEN_RULE_STATUS = "android.app.extra.AUTOMATIC_ZEN_RULE_STATUS";
	public static final String EXTRA_BLOCKED_STATE = "android.app.extra.BLOCKED_STATE";
	public static final String EXTRA_NOTIFICATION_CHANNEL_GROUP_ID = "android.app.extra.NOTIFICATION_CHANNEL_GROUP_ID";
	public static final String EXTRA_NOTIFICATION_CHANNEL_ID = "android.app.extra.NOTIFICATION_CHANNEL_ID";
	public static final String EXTRA_NOTIFICATION_POLICY = "android.app.extra.NOTIFICATION_POLICY";
	public static final String META_DATA_AUTOMATIC_RULE_TYPE = "android.service.zen.automatic.ruleType";
	public static final String META_DATA_RULE_INSTANCE_LIMIT = "android.service.zen.automatic.ruleInstanceLimit";

	private static final Map<String, NotificationChannel> CHANNEL_CACHE =
		Collections.synchronizedMap(new HashMap<>());

	private static final Map<String, NotificationChannelGroup> GROUP_CACHE =
		Collections.synchronizedMap(new HashMap<>());

	private int interruptionFilter = INTERRUPTION_FILTER_ALL;

	static List<NotificationChannel> channelsInGroup(String groupId) {
		List<NotificationChannel> result = new ArrayList<>();
		synchronized (CHANNEL_CACHE) {
			for (NotificationChannel channel : CHANNEL_CACHE.values()) {
				if (groupId == null ? channel.getGroup() == null
						: groupId.equals(channel.getGroup()))
					result.add(channel);
			}
		}
		return result;
	}

	private static int mpris_notification_id = -1;

	public void cancelAll() {
		if (OncrocNotificationClient.daemonMode()) {
			OncrocNotificationClient.cancelAll();
			return;
		}
		// Standalone mode has no Java-side registry of shown
		// ids to withdraw (the JNI layer owns them); nothing
		// reliable to do here today.
		if (mpris_notification_id != -1) {
			mpris_notification_id = -1;
			nativeCancelMPRIS();
		}
	}

	public void notify(String tag, int id, Notification notification) {
		if (notification.style instanceof MediaStyle) { // MPRIS content is handled by MediaSession implementation
			if (mpris_notification_id == -1) {
				Application application = ATLLoadedApp.getPrimaryApplication().getApplication();
				nativeShowMPRIS(application.getPackageName(), application.get_app_label());
				mpris_notification_id = id;
			}
			return;
		}

		if (OncrocNotificationClient.daemonMode()) {
			String result = OncrocNotificationClient.post(id, tag, notification.channelId,
				notification.title, notification.text, notification.ongoing,
				notification.actions);
			System.out.println("oncroc: notify id=" + id + " result=" + result);
			return;
		}

		System.out.println("notify(" + tag + ", " + id + ", " + notification + ") called");
		long builder = nativeInitBuilder();
		for (Notification.Action action : notification.actions) {
			int intentType = -1;
			Intent intent = null;
			if (action.intent != null) {
				intentType = action.intent.type;
				intent = action.intent.intent;
			}
			nativeAddAction(builder, action.title, intentType, intent);
		}
		int intentType = -1;
		Intent intent = null;
		if (notification.intent != null) {
			intentType = notification.intent.type;
			intent = notification.intent.intent;
		}
		String iconPath = notification.iconPath == null || notification.iconPath.endsWith(".xml") ? null : notification.iconPath;
		nativeShowNotification(builder, id, notification.title, notification.text, iconPath, notification.ongoing, intentType, intent);
	}

	public void notify(int id, Notification notification) {
		notify(null, id, notification);
	}

	public void cancel(String tag, final int id) {
		if (OncrocNotificationClient.daemonMode() && mpris_notification_id != id) {
			OncrocNotificationClient.cancel(id, tag);
			return;
		}
		// remove_notification doesn't work reliably when sent directly after add_notification in GNOME session.
		// So we give some extra delay here.
		new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
			@Override
			public void run() {
				if (mpris_notification_id == id) {
					mpris_notification_id = -1;
					nativeCancelMPRIS();
				} else {
					nativeCancel(id);
				}
			}
		}, 100);
	}

	public void cancel(int id) {
		cancel(null, id);
	}

	public void createNotificationChannel(NotificationChannel channel) {
		if (channel == null)
			return;
		CHANNEL_CACHE.put(channel.getId(), channel);
		if (OncrocNotificationClient.daemonMode())
			OncrocNotificationClient.createChannel(channel.getId(), channel.getName(),
				channel.getImportance());
	}

	protected native long nativeInitBuilder();
	protected native void nativeAddAction(long builder, String title, int intentType, Intent intent);
	protected native void nativeShowNotification(long builder, int id, String title, String text, String iconPath, boolean ongoing, int intentType, Intent intent);
	protected native void nativeShowMPRIS(String packageName, String identiy);
	protected native void nativeCancel(int id);
	protected native void nativeCancelMPRIS();

	/* Socket exchange for OncrocNotificationClient: sends the
	 * concatenated frames (authenticate + request) to the
	 * oncrocd Unix socket and returns the last response frame's
	 * payload, or null on any transport failure. */
	static native byte[] nativeOncrocCall(String socketPath, byte[] payload);

	public void createNotificationChannelGroup(NotificationChannelGroup group) {
		if (group != null)
			GROUP_CACHE.put(group.getId(), group);
	}

	public NotificationChannelGroup getNotificationChannelGroup(String groupId) {
		return GROUP_CACHE.get(groupId);
	}

	public void deleteNotificationChannelGroup(String groupId) {
		GROUP_CACHE.remove(groupId);
	}

	public List<NotificationChannel> getNotificationChannels() {
		return new ArrayList<>(CHANNEL_CACHE.values());
	}

	public List<NotificationChannelGroup> getNotificationChannelGroups() {
		return new ArrayList<>(GROUP_CACHE.values());
	}

	public boolean areNotificationsEnabled() {
		return true;
	}

	public void deleteNotificationChannel(String channelId) {
		CHANNEL_CACHE.remove(channelId);
		if (OncrocNotificationClient.daemonMode())
			OncrocNotificationClient.deleteChannel(channelId);
	}

	public NotificationChannel getNotificationChannel(String userId, String channelId) {
		return CHANNEL_CACHE.get(channelId);
	}

	public boolean areBubblesAllowed() {
		return false;
	}

	public boolean areBubblesEnabled() {
		return false;
	}

	public int getBubblePreference() {
		return BUBBLE_PREFERENCE_NONE;
	}

	public boolean canNotifyAsPackage(String pkg) {
		return pkg != null && pkg.equals(OncrocNotificationClient.packageName());
	}

	public boolean isNotificationPolicyAccessGranted() {
		return false;
	}

	public final int getCurrentInterruptionFilter() {
		return interruptionFilter;
	}

	public final void setInterruptionFilter(int interruptionFilter) {
		switch (interruptionFilter) {
		case INTERRUPTION_FILTER_UNKNOWN:
		case INTERRUPTION_FILTER_ALL:
		case INTERRUPTION_FILTER_PRIORITY:
		case INTERRUPTION_FILTER_NONE:
		case INTERRUPTION_FILTER_ALARMS:
			this.interruptionFilter = interruptionFilter;
			break;
		default:
			throw new IllegalArgumentException(
				"Invalid interruption filter " + interruptionFilter);
		}
	}

	public int getImportance() {
		int result = IMPORTANCE_UNSPECIFIED;
		synchronized (CHANNEL_CACHE) {
			for (NotificationChannel channel : CHANNEL_CACHE.values()) {
				if (result == IMPORTANCE_UNSPECIFIED
						|| channel.getImportance() < result)
					result = channel.getImportance();
			}
		}
		return result;
	}

	public void createNotificationChannelGroups(List<NotificationChannelGroup> groups) {}

	public void createNotificationChannels(List<NotificationChannel> channels) {
		if (channels != null) {
			for (NotificationChannel channel : channels)
				createNotificationChannel(channel);
		}
	}

	public StatusBarNotification[] getActiveNotifications() {
		if (!OncrocNotificationClient.daemonMode())
			return new StatusBarNotification[0];
		JSONArray items = OncrocNotificationClient.listMine();
		StatusBarNotification[] result = new StatusBarNotification[items.length()];
		for (int i = 0; i < items.length(); i++) {
			JSONObject item = items.optJSONObject(i);
			Notification notification = new Notification();
			notification.title = item.optString("title", null);
			notification.text = item.optString("text", null);
			notification.channelId = item.optString("channel_id", null);
			notification.ongoing = item.optBoolean("ongoing", false);
			JSONArray actions = item.optJSONArray("actions");
			if (actions != null) {
				for (int a = 0; a < actions.length(); a++) {
					Notification.Action action = new Notification.Action();
					action.title = actions.optString(a, null);
					notification.actions.add(action);
				}
			}
			String tag = item.has("tag") && !item.isNull("tag")
				? item.optString("tag") : null;
			result[i] = new StatusBarNotification(
				item.optString("package", OncrocNotificationClient.packageName()),
				item.optInt("id", 0), tag, notification,
				System.currentTimeMillis());
		}
		return result;
	}

	public NotificationChannel getNotificationChannel(String channel) {
		return CHANNEL_CACHE.get(channel);
	}
}
