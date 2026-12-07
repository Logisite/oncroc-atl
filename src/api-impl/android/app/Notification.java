package android.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.session.MediaSession;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcelable;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.List;

public class Notification implements Parcelable {

	public static final AudioAttributes AUDIO_ATTRIBUTES_DEFAULT = new AudioAttributes();

	public long when;

	public int audioStreamType;

	public int icon;

	public PendingIntent deleteIntent;

	public CharSequence tickerText;

	public int iconLevel;

	public RemoteViews bigContentView;

	public RemoteViews contentView;

	public RemoteViews headsUpContentView;

	public RemoteViews customContentView;

	public RemoteViews customBigContentView;

	public RemoteViews customHeadsUpContentView;

	public long[] vibrate;

	public int ledARGB;

	public int ledOnMS;

	public int ledOffMS;

	public int flags;

	public int defaults;

	public Uri sound;

	public AudioAttributes audioAttributes;

	public Bundle extras;

	public String category;

	public int number;

	public int color;

	public PendingIntent contentIntent;

	public PendingIntent fullScreenIntent;

	public Bitmap largeIcon;

	public RemoteViews tickerView;

	String group;

	int priority;

	int visibility;

	int groupAlertBehavior;

	int badgeIconType;

	String shortcutId;

	long timeoutAfter;

	boolean showWhen = true;

	String sortKey;

	CharSequence contentInfo;

	CharSequence subText;

	CharSequence settingsText;

	String shortCriticalText;

	boolean hasSummarizedContent;

	boolean usesChronometer;

	boolean chronometerCountDown;

	boolean localOnly;

	boolean colorized;

	boolean allowSystemGeneratedContextualActions;

	boolean requestPromotedOngoing;

	int foregroundServiceBehavior;

	android.content.LocusId locusId;

	CharSequence[] remoteInputHistory;

	int progressMax;

	int progress;

	boolean progressIndeterminate;

	Icon smallIcon;

	Icon largeIconIcon;

	Notification publicVersion;

	List<Person> persons = new ArrayList<Person>();

	List<Action> contextualActions = new ArrayList<Action>();

	String text;
	String title;
	List<Action> actions = new ArrayList<Action>();
	PendingIntent intent;
	String iconPath;
	boolean ongoing;
	String channelId;
	Style style;

	public String toString() {
		return "Notification [" + title + ", " + text + ", " + actions + "]";
	}

	public String getGroup() { return group; }

	public boolean isOngoing() {
		return ongoing;
	}

	public int describeContents() {
		return 0;
	}

	@Override
	public Notification clone() {
		Notification n = new Notification();
		n.when = when;
		n.audioStreamType = audioStreamType;
		n.icon = icon;
		n.deleteIntent = deleteIntent;
		n.tickerText = tickerText;
		n.iconLevel = iconLevel;
		n.bigContentView = bigContentView;
		n.contentView = contentView;
		n.headsUpContentView = headsUpContentView;
		n.customContentView = customContentView;
		n.customBigContentView = customBigContentView;
		n.customHeadsUpContentView = customHeadsUpContentView;
		n.vibrate = vibrate != null ? vibrate.clone() : null;
		n.ledARGB = ledARGB;
		n.ledOnMS = ledOnMS;
		n.ledOffMS = ledOffMS;
		n.flags = flags;
		n.defaults = defaults;
		n.sound = sound;
		n.audioAttributes = audioAttributes;
		n.extras = extras != null ? new Bundle(extras) : null;
		n.category = category;
		n.number = number;
		n.color = color;
		n.contentIntent = contentIntent;
		n.fullScreenIntent = fullScreenIntent;
		n.largeIcon = largeIcon;
		n.tickerView = tickerView;
		n.text = text;
		n.title = title;
		n.actions = new ArrayList<Action>(actions);
		n.intent = intent;
		n.iconPath = iconPath;
		n.ongoing = ongoing;
		n.channelId = channelId;
		n.style = style;
		n.group = group;
		n.priority = priority;
		n.visibility = visibility;
		n.groupAlertBehavior = groupAlertBehavior;
		n.badgeIconType = badgeIconType;
		n.shortcutId = shortcutId;
		n.timeoutAfter = timeoutAfter;
		n.showWhen = showWhen;
		n.sortKey = sortKey;
		n.contentInfo = contentInfo;
		n.subText = subText;
		n.settingsText = settingsText;
		n.shortCriticalText = shortCriticalText;
		n.hasSummarizedContent = hasSummarizedContent;
		n.usesChronometer = usesChronometer;
		n.chronometerCountDown = chronometerCountDown;
		n.localOnly = localOnly;
		n.colorized = colorized;
		n.allowSystemGeneratedContextualActions = allowSystemGeneratedContextualActions;
		n.requestPromotedOngoing = requestPromotedOngoing;
		n.foregroundServiceBehavior = foregroundServiceBehavior;
		n.locusId = locusId;
		n.remoteInputHistory = remoteInputHistory != null ? remoteInputHistory.clone() : null;
		n.progressMax = progressMax;
		n.progress = progress;
		n.progressIndeterminate = progressIndeterminate;
		n.smallIcon = smallIcon;
		n.largeIconIcon = largeIconIcon;
		n.publicVersion = publicVersion;
		n.persons = new ArrayList<Person>(persons);
		n.contextualActions = new ArrayList<Action>(contextualActions);
		return n;
	}

	public String getChannelId() {
		return channelId;
	}

	public void setChannelId(String channelId) {
		this.channelId = channelId;
	}

	public Icon getSmallIcon() {
		return smallIcon;
	}

	public Icon getLargeIcon() {
		return largeIconIcon;
	}

	public android.content.LocusId getLocusId() {
		return locusId;
	}

	public boolean getAllowSystemGeneratedContextualActions() {
		return allowSystemGeneratedContextualActions;
	}

	public boolean hasSummarizedContent() {
		return hasSummarizedContent;
	}

	public boolean isRequestPromotedOngoing() {
		return requestPromotedOngoing;
	}

	public int getBadgeIconType() {
		return badgeIconType;
	}

	public int getGroupAlertBehavior() {
		return groupAlertBehavior;
	}

	public CharSequence getSettingsText() {
		return settingsText;
	}

	public String getShortCriticalText() {
		return shortCriticalText;
	}

	public String getShortcutId() {
		return shortcutId;
	}

	public String getSortKey() {
		return sortKey;
	}

	public java.util.List<Action> getContextualActions() {
		return contextualActions;
	}

	public long getTimeoutAfter() {
		return timeoutAfter;
	}

	public static class Builder {
		private final Context mContext;
		private Notification notification;

		public Builder(Context context) {
			mContext = context;
			notification = new Notification();
		}

		public Builder(Context context, String tag) {
			this(context);
		}

		public Builder setWhen(long when) { notification.when = when; return this; }

		public Builder setSmallIcon(int icon, int level) {
			notification.iconPath = mContext.getString(icon);
			return this;
		}

		public Builder setContent(RemoteViews contentView) { notification.contentView = contentView; return this; }

		public Builder setTicker(CharSequence tickerText, RemoteViews contentView) { notification.tickerText = tickerText; notification.tickerView = contentView; return this; }

		public Builder setVibrate(long[] pattern) { notification.vibrate = pattern; return this; }

		public Builder setLights(int argb, int onMs, int offMs) { notification.ledARGB = argb; notification.ledOnMS = onMs; notification.ledOffMS = offMs; return this; }

		public Builder setOngoing(boolean ongoing) {
			notification.ongoing = ongoing;
			return this;
		}

		public Builder setChannelId(String channelId) {
			notification.channelId = channelId;
			return this;
		}

		public Builder setOnlyAlertOnce(boolean onlyAlertOnce) { if (onlyAlertOnce) notification.flags |= 0x8; else notification.flags &= ~0x8; return this; }

		public Builder setAutoCancel(boolean autoCancel) { if (autoCancel) notification.flags |= 0x10; else notification.flags &= ~0x10; return this; }

		public Builder setDefaults(int defaults) { notification.defaults = defaults; return this; }

		public Builder setContentTitle(CharSequence title) {
			notification.title = title != null ? title.toString() : null;
			return this;
		}

		public Builder setContentText(CharSequence text) {
			notification.text = text != null ? text.toString() : null;
			return this;
		}

		public Builder setContentInfo(CharSequence info) { notification.contentInfo = info; return this; }

		public Builder setContentIntent(PendingIntent intent) {
			notification.intent = intent;
			notification.contentIntent = intent;
			return this;
		}

		public Builder setDeleteIntent(PendingIntent intent) { notification.deleteIntent = intent; return this; }

		public Builder setFullScreenIntent(PendingIntent intent, boolean highPriority) { notification.fullScreenIntent = intent; return this; }

		public Builder setLargeIcon(Bitmap icon) { notification.largeIcon = icon; return this; }

		public Builder setNumber(int number) { notification.number = number; return this; }

		public Builder setProgress(int max, int progress, boolean indeterminate) { notification.progressMax = max; notification.progress = progress; notification.progressIndeterminate = indeterminate; return this; }

		public Builder setSubText(CharSequence subText) { notification.subText = subText; return this; }

		public Builder setUsesChronometer(boolean useChronometer) { notification.usesChronometer = useChronometer; return this; }

		public Builder setPriority(int priority) { notification.priority = priority; return this; }

		public Builder setShowWhen(boolean showWhen) { notification.showWhen = showWhen; return this; }

		public Builder setLocalOnly(boolean localOnly) { notification.localOnly = localOnly; return this; }

		public Builder setGroup(String group) { notification.group = group; return this; }

		public Builder setSortKey(String sortKey) { notification.sortKey = sortKey; return this; }

		public Builder setGroupSummary(boolean isGroupSummary) { if (isGroupSummary) notification.flags |= 0x200; else notification.flags &= ~0x200; return this; }

		public Builder setCategory(String category) { notification.category = category; return this; }

		public Builder setColor(int argb) { notification.color = argb; return this; }

		public Builder setVisibility(int visibility) { notification.visibility = visibility; return this; }

		public Builder setPublicVersion(Notification notification) { this.notification.publicVersion = notification; return this; }

		public Builder setSound(Uri sound, AudioAttributes audioAttributes) { notification.sound = sound; notification.audioAttributes = audioAttributes; return this; }

		public Builder addAction(Action action) {
			notification.actions.add(action);
			return this;
		}

		public Builder setStyle(Style style) {
			notification.style = style;
			if (style instanceof MediaStyle) {
				notification.ongoing = true;
			}
			return this;
		}

		public Builder setExtras(Bundle extras) { notification.extras = extras; return this; }

		public Builder setLargeIcon(Icon icon) { notification.largeIconIcon = icon; return this; }

		public Builder setRemoteInputHistory(CharSequence[] history) { notification.remoteInputHistory = history; return this; }

		public Builder setBadgeIconType(int iconType) { notification.badgeIconType = iconType; return this; }

		public Builder setSettingsText(CharSequence settingsText) { notification.settingsText = settingsText; return this; }

		public Builder setShortcutId(String shortcutId) { notification.shortcutId = shortcutId; return this; }

		public Builder setTimeoutAfter(long timeout) { notification.timeoutAfter = timeout; return this; }

		public Builder setGroupAlertBehavior(int groupAlertBehavior) { notification.groupAlertBehavior = groupAlertBehavior; return this; }

		public Builder setSound(Uri sound) { notification.sound = sound; return this; }

		public Builder setSmallIcon(int icon) { return this.setSmallIcon(icon, -1); }

		public Builder setTicker(CharSequence tickerText) { notification.tickerText = tickerText; return this; }

		public Builder addExtras(Bundle bundle) { if (bundle != null) { if (notification.extras == null) notification.extras = new Bundle(); notification.extras.putAll(bundle); } return this; }

		public Notification getNotification() {
			return notification;
		}

		public Builder addAction(int icon, CharSequence title, PendingIntent intent) {
			return addAction(new Action.Builder(icon, title, intent).build());
		}

		public Builder setActions(Action... actions) {
			if (actions != null) {
				for (Action action : actions) {
					if (action != null)
						addAction(action);
				}
			}
			return this;
		}

		public Builder addPerson(Person person) {
			if (person != null)
				notification.persons.add(person);
			return this;
		}

		public Builder addPerson(String uri) {
			return addPerson(new Person.Builder().setUri(uri).build());
		}

		public Builder setSmallIcon(Icon icon) {
			notification.smallIcon = icon;
			return this;
		}

		public Builder setChronometerCountDown(boolean countDown) {
			notification.chronometerCountDown = countDown;
			return this;
		}

		public Builder setColorized(boolean colorized) {
			notification.colorized = colorized;
			return this;
		}

		public Builder setForegroundServiceBehavior(int behavior) {
			notification.foregroundServiceBehavior = behavior;
			return this;
		}

		public Builder setHasSummarizedContent(boolean hasSummarizedContent) {
			notification.hasSummarizedContent = hasSummarizedContent;
			return this;
		}

		public Builder setRequestPromotedOngoing(boolean requestPromotedOngoing) {
			notification.requestPromotedOngoing = requestPromotedOngoing;
			return this;
		}

		public Builder setShortCriticalText(String text) {
			notification.shortCriticalText = text;
			return this;
		}

		public Builder setAllowSystemGeneratedContextualActions(boolean allow) {
			notification.allowSystemGeneratedContextualActions = allow;
			return this;
		}

		public Builder setLocusId(android.content.LocusId locusId) {
			notification.locusId = locusId;
			return this;
		}

		public Builder setCustomContentView(RemoteViews customContentView) {
			notification.customContentView = customContentView;
			return this;
		}

		public Builder setCustomBigContentView(RemoteViews customBigContentView) {
			notification.customBigContentView = customBigContentView;
			return this;
		}

		public Builder setCustomHeadsUpContentView(RemoteViews customHeadsUpContentView) {
			notification.customHeadsUpContentView = customHeadsUpContentView;
			return this;
		}

		public Builder setFlag(int flag, boolean value) {
			if (value)
				notification.flags |= flag;
			else
				notification.flags &= ~flag;
			return this;
		}

		public Notification build() {
			return notification;
		}
	}

	public static class Action {

		int icon;
		String title;
		PendingIntent intent;

		public String toString() {
			return "Action [" + icon + ", " + title + ", " + intent + "]";
		}

		public static final class Builder {

			private Action action;
			public Builder(int icon, CharSequence title, PendingIntent intent) {
				action = new Action();
				action.icon = icon;
				action.title = String.valueOf(title);
				action.intent = intent;
			}

			public Builder(Icon icon, CharSequence title, PendingIntent intent) {
				this(0, title, intent);
			}

			public Builder addExtras(Bundle extras) { return this; }

			public Builder addRemoteInput(RemoteInput remoteInput) { return this; }

			public Builder setAllowGeneratedReplies(boolean allowGeneratedReplies) { return this; }

			public Action build() {
				return action;
			}
		}
	}

	public static abstract class Style {}

	public static class MediaStyle extends Style {

		public MediaStyle setShowActionsInCompactView(int... viewActions) { return this; }

		public MediaStyle setMediaSession(MediaSession.Token token) { return this; }
	}

	public static class BigTextStyle extends Style {

		public BigTextStyle(Notification.Builder builder) {}

		public BigTextStyle setBigContentTitle(CharSequence title) { return this; }

		public BigTextStyle bigText(CharSequence text) { return this; }

		public BigTextStyle setSummaryText(CharSequence summaryText) { return this; }
	}

	public static class InboxStyle extends Style {

		public InboxStyle(Notification.Builder builder) {}

		public InboxStyle setBigContentTitle(CharSequence title) { return this; }

		public InboxStyle setSummaryText(CharSequence summaryText) { return this; }

		public InboxStyle addLine(CharSequence line) { return this; }
	}
}
