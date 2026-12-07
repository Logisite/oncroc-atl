package android.accessibilityservice;

import android.view.MotionEvent;

/* A touch gesture observed by an accessibility service in
 * touch-exploration mode. */
public class AccessibilityGestureEvent {

	private final int eventType;
	private final MotionEvent motionEvent;

	public AccessibilityGestureEvent(int eventType, MotionEvent motionEvent) {
		this.eventType = eventType;
		this.motionEvent = motionEvent;
	}

	public int getEventType() {
		return eventType;
	}

	public MotionEvent getMotionEvent() {
		return motionEvent;
	}
}
