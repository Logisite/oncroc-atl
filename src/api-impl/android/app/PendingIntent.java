package android.app;

import android.atl.ATLLoadedApp;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Parcelable;
import android.os.Process;
import android.os.UserHandle;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/* A tokenized intent kept in a process-wide registry.
 * Repeated get* calls with the same type, request code,
 * creator package and intent filter return the same
 * instance, mirroring the system service registry: flags
 * then decide whether the existing token is returned
 * as-is, updated, cancelled and recreated, or refused.
 * Sending dispatches through the creator context with
 * fill-in merging for mutable tokens; immutable tokens
 * ignore fill-in entirely, which is the Android rule. */
public class PendingIntent implements Parcelable {

	public static final int FLAG_ALLOW_UNSAFE_IMPLICIT_INTENT = 16777216;
	public static final int FLAG_MUTABLE = 33554432;
	public static final int FLAG_IMMUTABLE = 67108864;
	public static final int FLAG_UPDATE_CURRENT = 134217728;
	public static final int FLAG_CANCEL_CURRENT = 268435456;
	public static final int FLAG_NO_CREATE = 536870912;
	public static final int FLAG_ONE_SHOT = 1073741824;

	private static final int TYPE_ACTIVITY = 0;
	private static final int TYPE_SERVICE = 1;
	private static final int TYPE_BROADCAST = 2;

	private static final Map<Key, PendingIntent> REGISTRY = new HashMap<Key, PendingIntent>();

	// Snapshot of the filter-relevant intent fields, since
	// the caller's Intent object may be mutated after the
	// token is created and registry equality must not drift.
	private static final class Key {
		private final int type;
		private final boolean foreground;
		private final int requestCode;
		private final String creatorPackage;
		private final String action;
		private final Uri data;
		private final String dataType;
		private final String packageName;
		private final ComponentName component;
		private final Set<String> categories;

		Key(int type, boolean foreground, int requestCode, String creatorPackage, Intent intent) {
			this.type = type;
			this.foreground = foreground;
			this.requestCode = requestCode;
			this.creatorPackage = creatorPackage;
			this.action = intent.getAction();
			this.data = intent.getData();
			this.dataType = intent.getType();
			this.packageName = intent.getPackage();
			this.component = intent.getComponent();
			Set<String> intentCategories = intent.getCategories();
			this.categories = intentCategories == null
				? new LinkedHashSet<String>() : new LinkedHashSet<String>(intentCategories);
		}

		@Override
		public boolean equals(Object other) {
			if (!(other instanceof Key))
				return false;
			Key that = (Key)other;
			return type == that.type && foreground == that.foreground
				&& requestCode == that.requestCode
				&& Objects.equals(creatorPackage, that.creatorPackage)
				&& Objects.equals(action, that.action)
				&& Objects.equals(data, that.data)
				&& Objects.equals(dataType, that.dataType)
				&& Objects.equals(packageName, that.packageName)
				&& Objects.equals(component, that.component)
				&& categories.equals(that.categories);
		}

		@Override
		public int hashCode() {
			int hash = type + (foreground ? 1 : 0) + requestCode;
			hash += creatorPackage != null ? creatorPackage.hashCode() : 0;
			hash += action != null ? action.hashCode() : 0;
			hash += data != null ? data.hashCode() : 0;
			hash += dataType != null ? dataType.hashCode() : 0;
			hash += packageName != null ? packageName.hashCode() : 0;
			hash += component != null ? component.hashCode() : 0;
			for (String category : categories)
				hash += category.hashCode();
			return hash;
		}
	}

	public interface OnFinished {
		void onSendFinished(PendingIntent pendingIntent, Intent intent, int resultCode,
		                    String resultData, Bundle resultExtras);
	}

	public class CanceledException extends Exception {
		public CanceledException() {
			super();
		}

		public CanceledException(String message) {
			super(message);
		}
	}

	private int requestCode;
	Intent intent;
	int type; // 0: activity, 1: service, 2: broadcast

	private Intent[] intents;
	private final boolean foregroundService;
	private final boolean immutable;
	private final boolean oneShot;
	private final String creatorPackage;
	private final int creatorUid;
	private final Key key;
	private Context creatorContext;
	private volatile boolean canceled;

	private PendingIntent(Key key, Context creatorContext, int requestCode, Intent intent,
	                      Intent[] intents, int type, boolean foregroundService,
	                      boolean immutable, boolean oneShot, String creatorPackage, int creatorUid) {
		this.key = key;
		this.creatorContext = creatorContext;
		this.requestCode = requestCode;
		this.intent = intent;
		this.intents = intents;
		this.type = type;
		this.foregroundService = foregroundService;
		this.immutable = immutable;
		this.oneShot = oneShot;
		this.creatorPackage = creatorPackage;
		this.creatorUid = creatorUid;
	}

	private static Context captureContext(Context context) {
		try {
			Context application = context.getApplicationContext();
			return application != null ? application : context;
		} catch (Exception e) {
			return context;
		}
	}

	private static PendingIntent get(Context context, int requestCode, Intent intent,
	                                 Intent[] intents, int type, boolean foregroundService, int flags) {
		Objects.requireNonNull(context, "context");
		Objects.requireNonNull(intent, "intent");
		boolean immutable = (flags & FLAG_IMMUTABLE) != 0;
		boolean mutable = (flags & FLAG_MUTABLE) != 0;
		if (immutable && mutable)
			throw new IllegalArgumentException("Cannot set both FLAG_IMMUTABLE and FLAG_MUTABLE");
		int targetSdk = context.getApplicationInfo() != null
			? context.getApplicationInfo().targetSdkVersion : 0;
		if (targetSdk >= 31 && !immutable && !mutable)
			throw new IllegalArgumentException(
				"must specify FLAG_IMMUTABLE or FLAG_MUTABLE");
		String creatorPackage = context.getPackageName();
		Key key = new Key(type, foregroundService, requestCode, creatorPackage, intent);
		boolean noCreate = (flags & FLAG_NO_CREATE) != 0;
		boolean cancelCurrent = (flags & FLAG_CANCEL_CURRENT) != 0;
		boolean updateCurrent = (flags & FLAG_UPDATE_CURRENT) != 0;
		synchronized (REGISTRY) {
			PendingIntent existing = REGISTRY.get(key);
			if (existing != null && existing.canceled) {
				REGISTRY.remove(key);
				existing = null;
			}
			if (existing != null && cancelCurrent) {
				existing.cancelLocked();
				existing = null;
			}
			if (existing != null) {
				if (updateCurrent && !existing.immutable) {
					existing.intent = intent;
					existing.intents = intents;
					existing.creatorContext = captureContext(context);
				}
				return existing;
			}
			if (noCreate)
				return null;
			PendingIntent created = new PendingIntent(key, captureContext(context), requestCode,
				intent, intents, type, foregroundService, immutable, oneShot(flags),
				creatorPackage, Process.myUid());
			REGISTRY.put(key, created);
			return created;
		}
	}

	private static boolean oneShot(int flags) {
		return (flags & FLAG_ONE_SHOT) != 0;
	}

	public static PendingIntent getActivity(Context context, int requestCode, Intent intent, int flags) {
		return get(context, requestCode, intent, null, TYPE_ACTIVITY, false, flags);
	}

	public static PendingIntent getActivity(Context context, int requestCode, Intent intent, int flags, Bundle options) {
		return getActivity(context, requestCode, intent, flags);
	}

	public static PendingIntent getActivities(Context context, int requestCode, Intent[] intents, int flags) {
		Objects.requireNonNull(intents, "intents");
		if (intents.length == 0)
			throw new IllegalArgumentException("intents must not be empty");
		return get(context, requestCode, intents[0], intents, TYPE_ACTIVITY, false, flags);
	}

	public static PendingIntent getActivities(Context context, int requestCode, Intent[] intents, int flags, Bundle options) {
		return getActivities(context, requestCode, intents, flags);
	}

	public static PendingIntent getBroadcast(Context context, int requestCode, Intent intent, int flags) {
		return get(context, requestCode, intent, null, TYPE_BROADCAST, false, flags);
	}

	public static PendingIntent getService(Context context, int requestCode, Intent intent, int flags) {
		return get(context, requestCode, intent, null, TYPE_SERVICE, false, flags);
	}

	public static PendingIntent getForegroundService(Context context, int requestCode, Intent intent, int flags) {
		return get(context, requestCode, intent, null, TYPE_SERVICE, true, flags);
	}

	public IntentSender getIntentSender() {
		return new IntentSender(this);
	}

	public boolean isActivity() {
		return type == TYPE_ACTIVITY;
	}

	public boolean isService() {
		return type == TYPE_SERVICE;
	}

	public boolean isBroadcast() {
		return type == TYPE_BROADCAST;
	}

	public boolean isForegroundService() {
		return foregroundService;
	}

	public boolean isImmutable() {
		return immutable;
	}

	public String getCreatorPackage() {
		return creatorPackage;
	}

	public String getTargetPackage() {
		String target = intent != null ? intent.getPackage() : null;
		return target != null ? target : creatorPackage;
	}

	public int getCreatorUid() {
		return creatorUid;
	}

	public UserHandle getCreatorUserHandle() {
		return new UserHandle(UserHandle.getUserId(creatorUid));
	}

	public void cancel() {
		synchronized (REGISTRY) {
			cancelLocked();
		}
	}

	private void cancelLocked() {
		canceled = true;
		if (REGISTRY.get(key) == this)
			REGISTRY.remove(key);
	}

	private Intent mergeFillIn(Intent base, Intent fillIn) {
		if (fillIn == null || immutable)
			return base;
		Intent merged = new Intent(base);
		// The copy constructor shares the extras Bundle;
		// clone it so fill-in never mutates stored state.
		merged.replaceExtras(new Bundle(base.getExtras()));
		if (merged.getData() == null && fillIn.getData() != null)
			merged.setData(fillIn.getData());
		if (merged.getType() == null && fillIn.getType() != null)
			merged.setType(fillIn.getType());
		for (String category : fillIn.getCategories())
			merged.addCategory(category);
		if (fillIn.getExtras() != null)
			merged.putExtras(fillIn.getExtras());
		return merged;
	}

	private Context dispatchContext(Context context) {
		if (context != null)
			return context;
		if (creatorContext != null)
			return creatorContext;
		return ATLLoadedApp.getPrimaryApplication().getApplication();
	}

	private void dispatch(Context context, Intent fillIn) {
		Context ctx = dispatchContext(context);
		if (type == TYPE_ACTIVITY) {
			if (intents != null) {
				for (Intent target : intents)
					ctx.startActivity(mergeFillIn(target, fillIn));
			} else {
				ctx.startActivity(mergeFillIn(intent, fillIn));
			}
		} else if (type == TYPE_SERVICE) {
			ctx.startService(mergeFillIn(intent, fillIn));
		} else if (type == TYPE_BROADCAST) {
			ctx.sendBroadcast(mergeFillIn(intent, fillIn));
		}
	}

	private void sendInternal(Context context, int code, Intent fillIn, OnFinished finished, Handler handler)
			throws CanceledException {
		if (canceled)
			throw new CanceledException("PendingIntent is canceled");
		dispatch(context, fillIn);
		if (oneShot) {
			synchronized (REGISTRY) {
				cancelLocked();
			}
		}
		if (finished != null) {
			final Intent effective = mergeFillIn(intent, fillIn);
			Runnable notify = new Runnable() {
				public void run() {
					finished.onSendFinished(PendingIntent.this, effective, code, null, null);
				}
			};
			if (handler != null)
				handler.post(notify);
			else
				notify.run();
		}
	}

	public void send() throws CanceledException {
		sendInternal(null, 0, null, null, null);
	}

	public void send(int code) throws CanceledException {
		sendInternal(null, code, null, null, null);
	}

	public void send(Bundle options) throws CanceledException {
		sendInternal(null, 0, null, null, null);
	}

	public void send(Context context, int code, Intent fillInIntent) throws CanceledException {
		sendInternal(context, code, fillInIntent, null, null);
	}

	public void send(Context context, int code, Intent fillInIntent, OnFinished onFinished, Handler handler)
			throws CanceledException {
		sendInternal(context, code, fillInIntent, onFinished, handler);
	}

	public void send(Context context, int code, Intent fillInIntent, OnFinished onFinished, Handler handler, String resolvedType)
			throws CanceledException {
		sendInternal(context, code, fillInIntent, onFinished, handler);
	}

	public void send(Context context, int code, Intent fillInIntent, OnFinished onFinished, Handler handler,
	                 String resolvedType, Bundle options) throws CanceledException {
		sendInternal(context, code, fillInIntent, onFinished, handler);
	}

	public void send(int code, OnFinished onFinished, Handler handler) throws CanceledException {
		sendInternal(null, code, null, onFinished, handler);
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public String toString() {
		String kind = type == TYPE_ACTIVITY ? "activity"
			: type == TYPE_SERVICE ? (foregroundService ? "foreground service" : "service")
			: "broadcast";
		return "PendingIntent{type=" + kind + ", requestCode=" + requestCode
			+ ", creator=" + creatorPackage + ", canceled=" + canceled + "}";
	}
}
