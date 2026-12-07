package android.view.accessibility;

import android.os.Bundle;
import java.util.ArrayList;
import java.util.List;

/* Provider of virtual view hierarchies (custom views that
 * expose a fake subtree to accessibility services). */
public abstract class AccessibilityNodeProvider {

	public static final int NO_VIRTUAL_VIEW_ID = -1;

	public abstract AccessibilityNodeInfo createAccessibilityNodeInfo(int virtualViewId);

	public boolean performAction(int virtualViewId, int action, Bundle arguments) {
		return false;
	}

	public List<AccessibilityNodeInfo> findAccessibilityNodeInfosByText(String text) {
		return new ArrayList<AccessibilityNodeInfo>();
	}

	public List<AccessibilityNodeInfo> findAccessibilityNodeInfosByViewId(String viewId) {
		return new ArrayList<AccessibilityNodeInfo>();
	}

	public AccessibilityNodeInfo findFocus(int focus) {
		return null;
	}
}
