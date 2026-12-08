package android.content;

import android.app.PendingIntent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Parcelable;
import android.os.UserHandle;
import java.util.Objects;
import java.util.concurrent.Executor;

/* Token handed to other components so they can fire an
 * intent the creator configured. ATL tokens wrap the
 * in-process PendingIntent registry entry directly, so
 * sending a sender and sending its PendingIntent are the
 * same operation with different finish-callback shapes. */
public class IntentSender implements Parcelable {

	public interface OnFinished {
		void onSendFinished(IntentSender sender, Intent intent, int resultCode,
		                    String resultData, Bundle resultExtras);
	}

	public class SendIntentException extends Exception {
		public SendIntentException() {
			super();
		}

		public SendIntentException(String message) {
			super(message);
		}
	}

	private final PendingIntent pendingIntent;

	// ATL extension point: the SDK constructor is
	// package-private to android.app, but the token here is
	// a plain in-process reference, so the wrapping
	// constructor is public within this fork.
	public IntentSender(PendingIntent pendingIntent) {
		this.pendingIntent = pendingIntent;
	}

	private PendingIntent.OnFinished adapt(final OnFinished finished) {
		if (finished == null)
			return null;
		return new PendingIntent.OnFinished() {
			public void onSendFinished(PendingIntent pendingIntent, Intent intent, int resultCode,
			                           String resultData, Bundle resultExtras) {
				finished.onSendFinished(IntentSender.this, intent, resultCode, resultData, resultExtras);
			}
		};
	}

	public void sendIntent(Context context, int code, Intent fillInIntent, OnFinished onFinished, Handler handler)
			throws SendIntentException {
		sendIntent(context, code, fillInIntent, onFinished, handler, null);
	}

	public void sendIntent(Context context, int code, Intent fillInIntent, OnFinished onFinished, Handler handler,
	                       String resolvedType) throws SendIntentException {
		if (pendingIntent == null)
			throw new SendIntentException("IntentSender has no token");
		try {
			pendingIntent.send(context, code, fillInIntent, adapt(onFinished), handler, resolvedType);
		} catch (PendingIntent.CanceledException e) {
			throw new SendIntentException(e.getMessage());
		}
	}

	public void sendIntent(Context context, int code, Intent fillInIntent, String resolvedType, Bundle options,
	                       final Executor executor, final OnFinished onFinished) throws SendIntentException {
		if (pendingIntent == null)
			throw new SendIntentException("IntentSender has no token");
		// The finish callback must land on the caller's
		// executor, so adapt through PendingIntent inline
		// notification and forward from there.
		PendingIntent.OnFinished forwarding = null;
		if (onFinished != null) {
			forwarding = new PendingIntent.OnFinished() {
				public void onSendFinished(PendingIntent pendingIntent, final Intent intent,
				                           final int resultCode, final String resultData,
				                           final Bundle resultExtras) {
					Runnable deliver = new Runnable() {
						public void run() {
							onFinished.onSendFinished(IntentSender.this, intent, resultCode,
								resultData, resultExtras);
						}
					};
					if (executor != null)
						executor.execute(deliver);
					else
						deliver.run();
				}
			};
		}
		try {
			pendingIntent.send(context, code, fillInIntent, forwarding, null, resolvedType);
		} catch (PendingIntent.CanceledException e) {
			throw new SendIntentException(e.getMessage());
		}
	}

	public String getCreatorPackage() {
		return pendingIntent != null ? pendingIntent.getCreatorPackage() : null;
	}

	public String getTargetPackage() {
		return pendingIntent != null ? pendingIntent.getTargetPackage() : null;
	}

	public int getCreatorUid() {
		return pendingIntent != null ? pendingIntent.getCreatorUid() : -1;
	}

	public UserHandle getCreatorUserHandle() {
		return pendingIntent != null ? pendingIntent.getCreatorUserHandle() : null;
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof IntentSender
			&& Objects.equals(pendingIntent, ((IntentSender)other).pendingIntent);
	}

	@Override
	public int hashCode() {
		return pendingIntent != null ? pendingIntent.hashCode() : 0;
	}

	@Override
	public String toString() {
		return "IntentSender{" + pendingIntent + "}";
	}
}
