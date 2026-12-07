package android.widget;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/* Toasts surface on the desktop as notifications: there is
 * no separate toast window in the freedesktop model. They
 * post on a dedicated "Toasts" channel (created once per
 * process) because the daemon drops posts to unknown
 * channels, the same rule apps live under since API 26.
 * Custom-view toasts have no desktop rendering; their
 * shown/hidden lifecycle still fires for callbacks. */
public class Toast {

	public static final int LENGTH_LONG = 1;
	public static final int LENGTH_SHORT = 0;

	private static final String TOAST_CHANNEL_ID = "oncroc-toast";
	private static boolean toastChannelReady;

	/** Lifecycle callbacks for shown/hidden transitions. */
	public static abstract class Callback {
		public void onToastShown() {
		}

		public void onToastHidden() {
		}
	}

	private final Context mContext;
	private final Handler mHandler = new Handler();
	private final List<Callback> mCallbacks = new ArrayList<Callback>();
	private final Runnable mHideRunnable = new Runnable() {
		public void run() {
			hideNow();
		}
	};

	private CharSequence text;
	private int duration = LENGTH_SHORT;
	private View view;
	private int gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
	private int xOffset;
	private int yOffset;
	private float horizontalMargin;
	private float verticalMargin;
	private boolean showing;

	public Toast(Context context) {
		mContext = context;
	}

	public static Toast makeText(Context context, int resId, int duration) {
		return makeText(context, context.getString(resId), duration);
	}

	public static Toast makeText(Context context, CharSequence text, int duration) {
		Toast toast = new Toast(context);
		toast.text = text;
		toast.setDuration(duration);
		return toast;
	}

	public void show() {
		mHandler.removeCallbacks(mHideRunnable);
		if (!showing) {
			showing = true;
			for (Callback callback : callbackSnapshot())
				callback.onToastShown();
		}
		postNotification();
		long delayMs = duration == LENGTH_LONG ? 3500 : 2000;
		mHandler.postDelayed(mHideRunnable, delayMs);
	}

	public void cancel() {
		if (showing)
			hideNow();
	}

	private void hideNow() {
		mHandler.removeCallbacks(mHideRunnable);
		if (!showing)
			return;
		showing = false;
		NotificationManager manager = notificationManager();
		if (manager != null)
			manager.cancel(notificationId());
		for (Callback callback : callbackSnapshot())
			callback.onToastHidden();
	}

	private void postNotification() {
		if (text == null || text.length() == 0) {
			if (view != null)
				System.out.println("oncroc toast: custom view has no desktop rendering");
			return;
		}
		NotificationManager manager = notificationManager();
		if (manager == null)
			return;
		ensureToastChannel(manager);
		Notification notification = new Notification.Builder(mContext)
			.setChannelId(TOAST_CHANNEL_ID)
			.setContentText(text)
			.build();
		manager.notify(notificationId(), notification);
	}

	private void ensureToastChannel(NotificationManager manager) {
		if (toastChannelReady)
			return;
		manager.createNotificationChannel(new NotificationChannel(
			TOAST_CHANNEL_ID, "Toasts", NotificationManager.IMPORTANCE_DEFAULT));
		toastChannelReady = true;
	}

	private NotificationManager notificationManager() {
		// ATL Context declares no NOTIFICATION_SERVICE constant.
		return (NotificationManager) mContext.getSystemService("notification");
	}

	private int notificationId() {
		return System.identityHashCode(this);
	}

	private List<Callback> callbackSnapshot() {
		synchronized (mCallbacks) {
			return new ArrayList<Callback>(mCallbacks);
		}
	}

	public void addCallback(Callback callback) {
		if (callback == null)
			return;
		synchronized (mCallbacks) {
			mCallbacks.add(callback);
		}
	}

	public void removeCallback(Callback callback) {
		synchronized (mCallbacks) {
			mCallbacks.remove(callback);
		}
	}

	public View getView() {
		return view;
	}

	public void setView(View view) {
		this.view = view;
	}

	public void setText(int resId) {
		setText(mContext.getString(resId));
	}

	public void setText(CharSequence text) {
		this.text = text;
		if (showing) {
			NotificationManager manager = notificationManager();
			if (manager != null)
				manager.cancel(notificationId());
			postNotification();
		}
	}

	public int getDuration() {
		return duration;
	}

	public void setDuration(int duration) {
		if (duration != LENGTH_SHORT && duration != LENGTH_LONG)
			throw new IllegalArgumentException("duration must be LENGTH_SHORT or LENGTH_LONG");
		this.duration = duration;
	}

	public int getGravity() {
		return gravity;
	}

	public void setGravity(int gravity, int xOffset, int yOffset) {
		this.gravity = gravity;
		this.xOffset = xOffset;
		this.yOffset = yOffset;
	}

	public int getXOffset() {
		return xOffset;
	}

	public int getYOffset() {
		return yOffset;
	}

	public float getHorizontalMargin() {
		return horizontalMargin;
	}

	public float getVerticalMargin() {
		return verticalMargin;
	}

	public void setMargin(float horizontalMargin, float verticalMargin) {
		this.horizontalMargin = horizontalMargin;
		this.verticalMargin = verticalMargin;
	}
}
