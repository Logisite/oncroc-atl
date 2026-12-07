package android.view;

/** Interface for views that can be collapsed or expanded
 * (action-view search fields and friends). */
public interface CollapsibleActionView {

	void onActionViewCollapsed();

	void onActionViewExpanded();
}
