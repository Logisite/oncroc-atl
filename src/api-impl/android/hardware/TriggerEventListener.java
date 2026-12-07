package android.hardware;

/** Listener for one-shot trigger sensors. */
public abstract class TriggerEventListener {

	public TriggerEventListener() {
	}

	public abstract void onTrigger(TriggerEvent event);
}
