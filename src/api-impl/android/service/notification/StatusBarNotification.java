package android.service.notification;

import android.app.Notification;
import android.os.UserHandle;

public class StatusBarNotification {

	private final String pkg;
	private final String opPkg;
	private final int id;
	private final String tag;
	private final int uid;
	private final int initialPid;
	private final Notification notification;
	private final UserHandle user;
	private final String overrideGroupKey;
	private final long postTime;

	public StatusBarNotification(String pkg, String opPkg, int id, String tag, int uid,
			int initialPid, Notification notification, UserHandle user,
			String overrideGroupKey, long postTime) {
		this.pkg = pkg;
		this.opPkg = opPkg;
		this.id = id;
		this.tag = tag;
		this.uid = uid;
		this.initialPid = initialPid;
		this.notification = notification;
		this.user = user;
		this.overrideGroupKey = overrideGroupKey;
		this.postTime = postTime;
	}

	/* Convenience constructor for the daemon-backed active list. */
	public StatusBarNotification(String pkg, int id, String tag, Notification notification, long postTime) {
		this(pkg, pkg, id, tag, 0, 0, notification, null, null, postTime);
	}

	public String getPackageName() {
		return pkg;
	}

	public String getOpPackageName() {
		return opPkg;
	}

	public int getId() {
		return id;
	}

	public String getTag() {
		return tag;
	}

	public int getUid() {
		return uid;
	}

	public int getInitialPid() {
		return initialPid;
	}

	public Notification getNotification() {
		return notification;
	}

	public UserHandle getUser() {
		return user;
	}

	public String getOverrideGroupKey() {
		return overrideGroupKey;
	}

	public long getPostTime() {
		return postTime;
	}

	public boolean isClearable() {
		return notification == null || !notification.isOngoing();
	}
}
