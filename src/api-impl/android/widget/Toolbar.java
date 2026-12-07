package android.widget;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SubMenu;
import android.view.View;
import android.view.ViewGroup;
import com.android.internal.R;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/* Action bar surface: navigation button, logo, title and
 * subtitle block, custom children, and a menu. Layout is
 * the simple left-to-right (or gravity-pinned) packing the
 * API implies; the menu is a storage implementation behind
 * MenuInflater, with item clicks dispatched to item and
 * Toolbar listeners. Rendering menu items as action views
 * or an overflow popup is not wired yet (no ActionMenuView
 * in ATL), so showOverflowMenu reports false. */
public class Toolbar extends ViewGroup {

	public interface OnMenuItemClickListener {
		boolean onMenuItemClick(MenuItem item);
	}

	public static class LayoutParams extends ViewGroup.MarginLayoutParams {

		public static final int DEFAULT_GRAVITY = Gravity.START | Gravity.CENTER_VERTICAL;

		public int gravity = DEFAULT_GRAVITY;

		public LayoutParams(Context context, AttributeSet attrs) {
			super(context, attrs);
			TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.Toolbar_LayoutParams);
			gravity = a.getInt(R.styleable.Toolbar_LayoutParams_layout_gravity, gravity);
			a.recycle();
		}

		public LayoutParams(int width, int height) {
			super(width, height);
		}

		public LayoutParams(int width, int height, int gravity) {
			super(width, height);
			this.gravity = gravity;
		}

		public LayoutParams(LayoutParams source) {
			super(source);
			this.gravity = source.gravity;
		}

		public LayoutParams(ViewGroup.LayoutParams source) {
			super(source);
		}
	}

	private final ImageButton navButton;
	private final ImageView logoView;
	private final LinearLayout titleBlock;
	private final TextView titleText;
	private final TextView subtitleText;

	private MenuImpl menu;
	private OnMenuItemClickListener menuItemClickListener;
	private OnClickListener navigationClickListener;

	private CharSequence title;
	private CharSequence subtitle;
	private Drawable navigationIcon;
	private CharSequence navigationContentDescription;
	private Drawable collapseIcon;
	private CharSequence collapseContentDescription;
	private CharSequence logoDescription;
	private Drawable overflowIcon;

	private int contentInsetStart;
	private int contentInsetEnd;
	private int contentInsetLeft;
	private int contentInsetRight;
	private int contentInsetStartWithNavigation;
	private int contentInsetEndWithActions;
	private int titleMarginStart;
	private int titleMarginTop;
	private int titleMarginEnd;
	private int titleMarginBottom;
	private int popupTheme;

	public Toolbar(Context context) {
		this(context, null, 0, 0);
	}

	public Toolbar(Context context, AttributeSet attributeSet) {
		this(context, attributeSet, 0, 0);
	}

	public Toolbar(Context context, AttributeSet attributeSet, int defStyleAttr) {
		this(context, attributeSet, defStyleAttr, 0);
	}

	public Toolbar(Context context, AttributeSet attributeSet, int defStyleAttr, int defStyleRes) {
		super(context, attributeSet, defStyleAttr, defStyleRes);

		TypedArray a = context.obtainStyledAttributes(
		    attributeSet, R.styleable.Toolbar, defStyleAttr, defStyleRes);
		title = a.getString(R.styleable.Toolbar_title);
		subtitle = a.getString(R.styleable.Toolbar_subtitle);
		Drawable logo = a.getDrawable(R.styleable.Toolbar_logo);
		logoDescription = a.getString(R.styleable.Toolbar_logoDescription);
		navigationIcon = a.getDrawable(R.styleable.Toolbar_navigationIcon);
		navigationContentDescription = a.getString(R.styleable.Toolbar_navigationContentDescription);
		collapseIcon = a.getDrawable(R.styleable.Toolbar_collapseIcon);
		collapseContentDescription = a.getString(R.styleable.Toolbar_collapseContentDescription);
		contentInsetStart = a.getDimensionPixelSize(R.styleable.Toolbar_contentInsetStart, 0);
		contentInsetEnd = a.getDimensionPixelSize(R.styleable.Toolbar_contentInsetEnd, 0);
		contentInsetLeft = a.getDimensionPixelSize(R.styleable.Toolbar_contentInsetLeft, 0);
		contentInsetRight = a.getDimensionPixelSize(R.styleable.Toolbar_contentInsetRight, 0);
		contentInsetStartWithNavigation = a.getDimensionPixelSize(
			R.styleable.Toolbar_contentInsetStartWithNavigation, 0);
		contentInsetEndWithActions = a.getDimensionPixelSize(
			R.styleable.Toolbar_contentInsetEndWithActions, 0);
		titleMarginStart = a.getDimensionPixelSize(R.styleable.Toolbar_titleMarginStart, 0);
		titleMarginTop = a.getDimensionPixelSize(R.styleable.Toolbar_titleMarginTop, 0);
		titleMarginEnd = a.getDimensionPixelSize(R.styleable.Toolbar_titleMarginEnd, 0);
		titleMarginBottom = a.getDimensionPixelSize(R.styleable.Toolbar_titleMarginBottom, 0);
		popupTheme = a.getResourceId(R.styleable.Toolbar_popupTheme, 0);
		a.recycle();

		navButton = new ImageButton(context);
		navButton.setOnClickListener(new OnClickListener() {
			public void onClick(View view) {
				if (navigationClickListener != null)
					navigationClickListener.onClick(view);
			}
		});
		addView(navButton, new LayoutParams(
			LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

		logoView = new ImageView(context);
		addView(logoView, new LayoutParams(
			LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

		titleBlock = new LinearLayout(context);
		titleBlock.setOrientation(LinearLayout.VERTICAL);
		titleText = new TextView(context);
		subtitleText = new TextView(context);
		titleBlock.addView(titleText, new LinearLayout.LayoutParams(
			LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
		titleBlock.addView(subtitleText, new LinearLayout.LayoutParams(
			LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
		addView(titleBlock, new LayoutParams(
			LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

		if (navigationIcon != null)
			navButton.setImageDrawable(navigationIcon);
		if (logo != null)
			setLogo(logo);
		if (title != null)
			setTitle(title);
		if (subtitle != null)
			setSubtitle(subtitle);
		refreshNavVisibility();
	}

	private void refreshNavVisibility() {
		boolean show = navigationIcon != null
			|| navigationClickListener != null
			|| navigationContentDescription != null;
		navButton.setVisibility(show ? VISIBLE : GONE);
	}

	public CharSequence getTitle() {
		return title;
	}

	public void setTitle(CharSequence title) {
		this.title = title;
		titleText.setText(title != null ? title : "");
		titleText.setVisibility(title != null && title.length() > 0 ? VISIBLE : GONE);
		requestLayout();
	}

	public void setTitle(int resId) {
		setTitle(getContext().getString(resId));
	}

	public CharSequence getSubtitle() {
		return subtitle;
	}

	public void setSubtitle(CharSequence subtitle) {
		this.subtitle = subtitle;
		subtitleText.setText(subtitle != null ? subtitle : "");
		subtitleText.setVisibility(subtitle != null && subtitle.length() > 0 ? VISIBLE : GONE);
		requestLayout();
	}

	public void setSubtitle(int resId) {
		setSubtitle(getContext().getString(resId));
	}

	public void setTitleTextAppearance(Context context, int resId) {
		if (titleText != null)
			titleText.setTextAppearance(context, resId);
	}

	public void setSubtitleTextAppearance(Context context, int resId) {
		if (subtitleText != null)
			subtitleText.setTextAppearance(context, resId);
	}

	public void setTitleTextColor(int color) {
		if (titleText != null)
			titleText.setTextColor(color);
	}

	public void setSubtitleTextColor(int color) {
		if (subtitleText != null)
			subtitleText.setTextColor(color);
	}

	public Drawable getLogo() {
		return logoView.getDrawable();
	}

	public void setLogo(Drawable drawable) {
		logoView.setImageDrawable(drawable);
		logoView.setVisibility(drawable != null ? VISIBLE : GONE);
		requestLayout();
	}

	public void setLogo(int resId) {
		setLogo(resId != 0 ? getContext().getDrawable(resId) : null);
	}

	public CharSequence getLogoDescription() {
		return logoDescription;
	}

	public void setLogoDescription(CharSequence description) {
		logoDescription = description;
		logoView.setContentDescription(description);
	}

	public void setLogoDescription(int resId) {
		setLogoDescription(getContext().getString(resId));
	}

	public Drawable getNavigationIcon() {
		return navigationIcon;
	}

	public void setNavigationIcon(Drawable drawable) {
		navigationIcon = drawable;
		navButton.setImageDrawable(drawable);
		refreshNavVisibility();
		requestLayout();
	}

	public void setNavigationIcon(int resId) {
		setNavigationIcon(resId != 0 ? getContext().getDrawable(resId) : null);
	}

	public CharSequence getNavigationContentDescription() {
		return navigationContentDescription;
	}

	public void setNavigationContentDescription(CharSequence description) {
		navigationContentDescription = description;
		navButton.setContentDescription(description);
		refreshNavVisibility();
	}

	public void setNavigationContentDescription(int resId) {
		setNavigationContentDescription(getContext().getString(resId));
	}

	public void setNavigationOnClickListener(OnClickListener listener) {
		navigationClickListener = listener;
		refreshNavVisibility();
	}

	public Drawable getCollapseIcon() {
		return collapseIcon;
	}

	public void setCollapseIcon(Drawable drawable) {
		collapseIcon = drawable;
	}

	public void setCollapseIcon(int resId) {
		collapseIcon = resId != 0 ? getContext().getDrawable(resId) : null;
	}

	public CharSequence getCollapseContentDescription() {
		return collapseContentDescription;
	}

	public void setCollapseContentDescription(CharSequence description) {
		collapseContentDescription = description;
	}

	public void setCollapseContentDescription(int resId) {
		setCollapseContentDescription(getContext().getString(resId));
	}

	public Drawable getOverflowIcon() {
		return overflowIcon;
	}

	public void setOverflowIcon(Drawable drawable) {
		overflowIcon = drawable;
	}

	public void setPopupTheme(int resId) {
		popupTheme = resId;
	}

	public int getPopupTheme() {
		return popupTheme;
	}

	public void setContentInsetsAbsolute(int start, int end) {
		contentInsetLeft = start;
		contentInsetRight = end;
		contentInsetStart = start;
		contentInsetEnd = end;
		requestLayout();
	}

	public void setContentInsetsRelative(int start, int end) {
		contentInsetStart = start;
		contentInsetEnd = end;
		requestLayout();
	}

	public void setContentInsetStartWithNavigation(int inset) {
		contentInsetStartWithNavigation = inset;
	}

	public void setContentInsetEndWithActions(int inset) {
		contentInsetEndWithActions = inset;
	}

	public int getContentInsetStart() {
		return contentInsetStart;
	}

	public int getContentInsetEnd() {
		return contentInsetEnd;
	}

	public int getContentInsetLeft() {
		return contentInsetLeft;
	}

	public int getContentInsetRight() {
		return contentInsetRight;
	}

	public int getContentInsetStartWithNavigation() {
		return contentInsetStartWithNavigation;
	}

	public int getContentInsetEndWithActions() {
		return contentInsetEndWithActions;
	}

	/* LTR in ATL: current insets are the configured ones. */
	public int getCurrentContentInsetStart() {
		return getContentInsetStart();
	}

	public int getCurrentContentInsetEnd() {
		return getContentInsetEnd();
	}

	public int getCurrentContentInsetLeft() {
		return getContentInsetLeft();
	}

	public int getCurrentContentInsetRight() {
		return getContentInsetRight();
	}

	public void setTitleMargin(int start, int top, int end, int bottom) {
		titleMarginStart = start;
		titleMarginTop = top;
		titleMarginEnd = end;
		titleMarginBottom = bottom;
		requestLayout();
	}

	public int getTitleMarginStart() {
		return titleMarginStart;
	}

	public int getTitleMarginTop() {
		return titleMarginTop;
	}

	public int getTitleMarginEnd() {
		return titleMarginEnd;
	}

	public int getTitleMarginBottom() {
		return titleMarginBottom;
	}

	public Menu getMenu() {
		if (menu == null)
			menu = new MenuImpl(this);
		return menu;
	}

	public void inflateMenu(int menuRes) {
		new MenuInflater(getContext()).inflate(menuRes, getMenu());
		requestLayout();
	}

	public void setOnMenuItemClickListener(OnMenuItemClickListener listener) {
		menuItemClickListener = listener;
	}

	/* No action views or overflow popup are rendered yet,
	 * so there is nothing showing to hide. */
	public boolean showOverflowMenu() {
		return false;
	}

	public boolean hideOverflowMenu() {
		return false;
	}

	public boolean isOverflowMenuShowing() {
		return false;
	}

	public void dismissPopupMenus() {
	}

	/* No action views are rendered, so none can be
	 * expanded; kept for CollapsibleActionView parity. */
	public boolean hasExpandedActionView() {
		return false;
	}

	public void collapseActionView() {
	}

	boolean dispatchMenuItemClick(MenuItem item) {
		if (menuItemClickListener != null && menuItemClickListener.onMenuItemClick(item))
			return true;
		return false;
	}

	@Override
	protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
		int width = getPaddingLeft() + getPaddingRight()
			+ contentInsetStart + contentInsetEnd;
		int maxHeight = 0;
		int hSpec = MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.EXACTLY
			? MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(heightMeasureSpec),
				MeasureSpec.AT_MOST)
			: heightMeasureSpec;
		for (int i = 0; i < getChildCount(); i++) {
			View child = getChildAt(i);
			if (child.getVisibility() == GONE)
				continue;
			measureChild(child,
				MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), hSpec);
			width += child.getMeasuredWidth();
			maxHeight = Math.max(maxHeight, child.getMeasuredHeight());
		}
		width += titleMarginStart + titleMarginEnd;
		int height = maxHeight + titleMarginTop + titleMarginBottom
			+ getPaddingTop() + getPaddingBottom();
		setMeasuredDimension(
			resolveOrSpec(width, widthMeasureSpec),
			resolveOrSpec(height, heightMeasureSpec));
	}

	private static int resolveOrSpec(int size, int spec) {
		int mode = MeasureSpec.getMode(spec);
		if (mode == MeasureSpec.EXACTLY)
			return MeasureSpec.getSize(spec);
		if (mode == MeasureSpec.AT_MOST)
			return Math.min(size, MeasureSpec.getSize(spec));
		return size;
	}

	@Override
	protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
		int width = right - left;
		int height = bottom - top;
		int x = getPaddingLeft() + contentInsetStart;
		int rightX = width - getPaddingRight() - contentInsetEnd;
		int availTop = getPaddingTop() + titleMarginTop;
		int availBottom = height - getPaddingBottom() - titleMarginBottom;

		// Internal block first, then custom children that
		// were not gravity-pinned to the end.
		for (int pass = 0; pass < 2; pass++) {
			for (int i = 0; i < getChildCount(); i++) {
				View child = getChildAt(i);
				if (child.getVisibility() == GONE)
					continue;
				int gravity = gravityOf(child);
				boolean endPinned = (gravity & Gravity.END) != 0
					|| (gravity & Gravity.HORIZONTAL_GRAVITY_MASK) == Gravity.RIGHT;
				if ((pass == 0) == endPinned)
					continue;
				int childWidth = child.getMeasuredWidth();
				int childHeight = child.getMeasuredHeight();
				int childLeft;
				if (endPinned) {
					rightX -= childWidth;
					childLeft = rightX;
				} else {
					childLeft = x;
					x += childWidth;
					if (child == titleBlock)
						x += titleMarginStart;
				}
				int childTop;
				if ((gravity & Gravity.TOP) != 0)
					childTop = availTop;
				else if ((gravity & Gravity.BOTTOM) != 0)
					childTop = availBottom - childHeight;
				else
					childTop = availTop + (availBottom - availTop - childHeight) / 2;
				child.layout(childLeft, childTop,
					childLeft + childWidth, childTop + childHeight);
			}
		}
	}

	private int gravityOf(View child) {
		ViewGroup.LayoutParams lp = child.getLayoutParams();
		if (lp instanceof LayoutParams)
			return ((LayoutParams) lp).gravity;
		return LayoutParams.DEFAULT_GRAVITY;
	}

	@Override
	protected LayoutParams generateDefaultLayoutParams() {
		return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
	}

	@Override
	public LayoutParams generateLayoutParams(AttributeSet attrs) {
		return new LayoutParams(getContext(), attrs);
	}

	@Override
	protected LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) {
		if (p instanceof LayoutParams)
			return new LayoutParams((LayoutParams) p);
		return new LayoutParams(p);
	}

	@Override
	protected boolean checkLayoutParams(ViewGroup.LayoutParams p) {
		return p instanceof LayoutParams;
	}

	@Override
	public boolean onTouchEvent(MotionEvent event) {
		return super.onTouchEvent(event);
	}

	// No supertype declares this hook in ATL; parity only.
	public void onRtlPropertiesChanged(int layoutDirection) {
	}

	// ATL View declares no attach hooks; kept for parity.
	protected void onAttachedToWindow() {
	}

	protected void onDetachedFromWindow() {
	}

	// Hierarchy state saving is not implemented in ATL yet
	// (AbsSavedState is an empty stub); parity only.
	protected Parcelable onSaveInstanceState() {
		return null;
	}

	protected void onRestoreInstanceState(Parcelable state) {
	}

	/* ---- Storage menu implementation -------------------- */

	private static class MenuItemImpl implements MenuItem {
		final int groupId;
		final int itemId;
		final int order;
		CharSequence title;
		CharSequence titleCondensed;
		Drawable icon;
		ColorStateList iconTintList;
		boolean visible = true;
		boolean enabled = true;
		boolean checkable;
		boolean checked;
		int showAsAction;
		View actionView;
		SubMenuImpl subMenu;
		Intent intent;
		char alphabeticShortcut;
		char numericShortcut;
		OnMenuItemClickListener clickListener;
		OnActionExpandListener expandListener;
		boolean actionViewExpanded;

		MenuItemImpl(int groupId, int itemId, int order, CharSequence title) {
			this.groupId = groupId;
			this.itemId = itemId;
			this.order = order;
			this.title = title;
		}

		public MenuItem setIcon(int iconRes) {
			return this;
		}

		public MenuItem setVisible(boolean visible) {
			this.visible = visible;
			return this;
		}

		public MenuItem setChecked(boolean checked) {
			this.checked = checked;
			return this;
		}

		public MenuItem setEnabled(boolean enabled) {
			this.enabled = enabled;
			return this;
		}

		public MenuItem setCheckable(boolean checkable) {
			this.checkable = checkable;
			return this;
		}

		public boolean isCheckable() {
			return checkable;
		}

		public MenuItem setTitleCondensed(CharSequence titleCondensed) {
			this.titleCondensed = titleCondensed;
			return this;
		}

		public MenuItem setTitle(CharSequence title) {
			this.title = title;
			return this;
		}

		public MenuItem setTitle(int resId) {
			this.title = "";
			return this;
		}

		public MenuItem setActionView(View actionView) {
			this.actionView = actionView;
			return this;
		}

		public MenuItem setActionView(int resId) {
			return this;
		}

		public View getActionView() {
			return actionView;
		}

		public void setShowAsAction(int action) {
			showAsAction = action;
		}

		public MenuItem setShowAsActionFlags(int action) {
			showAsAction = action;
			return this;
		}

		public int getItemId() {
			return itemId;
		}

		public int getGroupId() {
			return groupId;
		}

		public MenuItem setOnMenuItemClickListener(OnMenuItemClickListener listener) {
			clickListener = listener;
			return this;
		}

		public boolean isVisible() {
			return visible;
		}

		public Drawable getIcon() {
			return icon;
		}

		public MenuItem setIcon(Drawable icon) {
			this.icon = icon;
			return this;
		}

		public SubMenu getSubMenu() {
			return subMenu;
		}

		public boolean hasSubMenu() {
			return subMenu != null;
		}

		public MenuItem setOnActionExpandListener(OnActionExpandListener listener) {
			expandListener = listener;
			return this;
		}

		public boolean isChecked() {
			return checked;
		}

		public MenuItem setAlphabeticShortcut(char alphaChar) {
			alphabeticShortcut = alphaChar;
			return this;
		}

		public MenuItem setShortcut(char numeric, char alpha) {
			numericShortcut = numeric;
			alphabeticShortcut = alpha;
			return this;
		}

		public MenuItem setNumericShortcut(char numericChar) {
			numericShortcut = numericChar;
			return this;
		}

		public int getOrder() {
			return order;
		}

		public boolean isEnabled() {
			return enabled;
		}

		public CharSequence getTitleCondensed() {
			return titleCondensed != null ? titleCondensed : title;
		}

		public CharSequence getTitle() {
			return title;
		}

		public boolean expandActionView() {
			if (actionView == null)
				return false;
			if (expandListener != null && !expandListener.onMenuItemActionExpand(this))
				return false;
			actionViewExpanded = true;
			return true;
		}

		public boolean collapseActionView() {
			if (!actionViewExpanded)
				return false;
			if (expandListener != null && !expandListener.onMenuItemActionCollapse(this))
				return false;
			actionViewExpanded = false;
			return true;
		}

		public boolean isActionViewExpanded() {
			return actionViewExpanded;
		}

		public MenuItem setIntent(Intent intent) {
			this.intent = intent;
			return this;
		}

		public MenuItem setIconTintList(ColorStateList tint) {
			iconTintList = tint;
			return this;
		}
	}

	private static class MenuImpl implements Menu {
		final Toolbar owner;
		final List<MenuItemImpl> items = new ArrayList<MenuItemImpl>();
		private int nextOrderSeq;

		MenuImpl(Toolbar owner) {
			this.owner = owner;
		}

		private void sortItems() {
			Collections.sort(items, new Comparator<MenuItemImpl>() {
				public int compare(MenuItemImpl a, MenuItemImpl b) {
					return Integer.compare(a.order, b.order);
				}
			});
		}

		public MenuItem add(int groupId, int itemId, int order, CharSequence title) {
			MenuItemImpl item = new MenuItemImpl(groupId, itemId, order, title);
			items.add(item);
			sortItems();
			return item;
		}

		public MenuItem add(int groupId, int itemId, int order, int titleRes) {
			return add(groupId, itemId, order, "");
		}

		public MenuItem add(int id) {
			return add(0, id, 0, "");
		}

		public MenuItem add(CharSequence title) {
			return add(0, Menu.NONE, 0, title);
		}

		public SubMenu addSubMenu(int id) {
			return addSubMenu(0, id, 0, "");
		}

		public SubMenu addSubMenu(int groupId, int itemId, int order, CharSequence title) {
			SubMenuImpl subMenu = new SubMenuImpl(owner, groupId, itemId, order, title);
			items.add(subMenu.headerItem);
			sortItems();
			return subMenu;
		}

		public SubMenu addSubMenu(int groupId, int itemId, int order, int titleRes) {
			return addSubMenu(groupId, itemId, order, "");
		}

		public MenuItem findItem(int id) {
			for (MenuItemImpl item : items)
				if (item.itemId == id)
					return item;
			return null;
		}

		public MenuItem getItem(int index) {
			return items.get(index);
		}

		public void clear() {
			items.clear();
		}

		public void removeItem(int id) {
			for (int i = items.size() - 1; i >= 0; i--)
				if (items.get(i).itemId == id)
					items.remove(i);
		}

		public void removeGroup(int groupId) {
			for (int i = items.size() - 1; i >= 0; i--)
				if (items.get(i).groupId == groupId)
					items.remove(i);
		}

		public int size() {
			return items.size();
		}

		public boolean hasVisibleItems() {
			for (MenuItemImpl item : items)
				if (item.visible)
					return true;
			return false;
		}

		public void setGroupCheckable(int group, boolean checkable, boolean exclusive) {
			for (MenuItemImpl item : items)
				if (item.groupId == group)
					item.checkable = checkable;
		}

		public void setGroupVisible(int group, boolean visible) {
			for (MenuItemImpl item : items)
				if (item.groupId == group)
					item.visible = visible;
		}

		public int addIntentOptions(int groupId, int itemId, int order,
		                            ComponentName caller, Intent[] specifics, Intent intent,
		                            int flags, MenuItem[] outSpecificItems) {
			// No intent resolution against installed apps in
			// the storage menu; callers get zero added items.
			return 0;
		}

		public void close() {
		}

		/* Internal dispatch used when an item is activated:
		 * item listener first, then the Toolbar listener,
		 * then checkable toggling, mirroring AOSP order. */
		boolean performItemClick(MenuItem item) {
			if (!(item instanceof MenuItemImpl))
				return false;
			MenuItemImpl impl = (MenuItemImpl) item;
			if (impl.clickListener != null && impl.clickListener.onMenuItemClick(item))
				return true;
			if (owner != null && owner.dispatchMenuItemClick(item))
				return true;
			if (impl.checkable) {
				impl.checked = !impl.checked;
				return true;
			}
			return false;
		}
	}

	private static class SubMenuImpl extends MenuImpl implements SubMenu {
		final MenuItemImpl headerItem;
		CharSequence headerTitle;
		Drawable headerIcon;
		View headerView;

		SubMenuImpl(Toolbar owner, int groupId, int itemId, int order, CharSequence title) {
			super(owner);
			headerItem = new MenuItemImpl(groupId, itemId, order, title);
			headerItem.subMenu = this;
			headerTitle = title;
		}

		public MenuItem getItem() {
			return headerItem;
		}

		public void clearHeader() {
			headerTitle = null;
			headerIcon = null;
			headerView = null;
		}

		public SubMenu setIcon(Drawable icon) {
			headerIcon = icon;
			headerItem.icon = icon;
			return this;
		}

		public SubMenu setHeaderTitle(CharSequence title) {
			headerTitle = title;
			headerItem.title = title;
			return this;
		}

		public SubMenu setHeaderTitle(int titleRes) {
			return this;
		}

		public SubMenu setHeaderIcon(int iconRes) {
			return this;
		}

		public SubMenu setHeaderView(View view) {
			headerView = view;
			return this;
		}
	}
}
