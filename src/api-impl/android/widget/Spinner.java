package android.widget;

import android.R;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.database.DataSetObserver;
import android.graphics.drawable.Drawable;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.PointerIcon;
import android.view.View;
import android.view.ViewGroup;

public class Spinner extends AbsSpinner {

	public static final int MODE_DIALOG = 0;
	public static final int MODE_DROPDOWN = 1;

	private Observer observer;
	private Drawable popupBackground;
	private int mode = MODE_DROPDOWN;
	private int gravity = Gravity.CENTER_HORIZONTAL;
	private int dropDownWidth = ViewGroup.LayoutParams.WRAP_CONTENT;
	private int dropDownHorizontalOffset;
	private int dropDownVerticalOffset;
	private CharSequence prompt;
	private AdapterView.OnItemClickListener itemClickListener;
	private Context popupContext;

	public Spinner(Context context) {
		this(context, null, 0, MODE_DROPDOWN, null);
	}

	public Spinner(Context context, int mode) {
		this(context, null, 0, mode, null);
	}

	public Spinner(Context context, AttributeSet attributeSet) {
		this(context, attributeSet, 0, MODE_DROPDOWN, null);
	}

	public Spinner(Context context, AttributeSet attributeSet, int defStyle) {
		this(context, attributeSet, defStyle, MODE_DROPDOWN, null);
	}

	public Spinner(Context context, AttributeSet attributeSet, int defStyleAttr, int mode) {
		this(context, attributeSet, defStyleAttr, 0, mode, null);
	}

	public Spinner(Context context, AttributeSet attributeSet, int defStyleAttr, int mode,
	               Resources.Theme popupTheme) {
		this(context, attributeSet, defStyleAttr, 0, mode, popupTheme);
	}

	public Spinner(Context context, AttributeSet attributeSet, int defStyleAttr, int defStyleRes,
	               int mode, Resources.Theme popupTheme) {
		super(context, attributeSet, defStyleAttr, defStyleRes);
		haveCustomMeasure = false;
		this.mode = mode;
		popupContext = context;

		TypedArray a = context.obtainStyledAttributes(attributeSet, R.styleable.Spinner, defStyleAttr, defStyleRes);
		popupBackground = a.getDrawable(R.styleable.Spinner_popupBackground);
		prompt = a.getString(R.styleable.Spinner_prompt);
		gravity = a.getInt(R.styleable.Spinner_gravity, gravity);
		dropDownWidth = a.getDimensionPixelSize(
			R.styleable.Spinner_dropDownWidth, dropDownWidth);
		this.mode = a.getInt(R.styleable.Spinner_spinnerMode, mode);
		a.recycle();
	}

	@Override
	protected native long native_constructor(Context context, AttributeSet attrs);
	protected native void native_setAdapter(long widget, SpinnerAdapter adapter);
	@Override
	protected native void native_setBackgroundDrawable(long widget, long paintable);
	@Override
	protected native void native_setBackgroundColor(long widget, int color);

	@Override
	public boolean onTouchEvent(MotionEvent event) {
		return native_gtkEventPropagation();
	}

	public void setAdapter(SpinnerAdapter adapter) {
		if (observer == null)
			observer = new Observer();
		SpinnerAdapter oldAdapter = getAdapter();
		if (oldAdapter != null)
			oldAdapter.unregisterDataSetObserver(observer);
		super.setAdapter(adapter);
		if (adapter != null)
			adapter.registerDataSetObserver(observer);
		native_setAdapter(this.widget, adapter);
	}

	public SpinnerAdapter getAdapter() {
		return (SpinnerAdapter)super.getAdapter();
	}

	@Override
	public native void setOnItemSelectedListener(AdapterView.OnItemSelectedListener listener);

	private class Observer extends DataSetObserver {

		@Override
		public void onChanged() {
			Spinner.this.native_setAdapter(widget, getAdapter());
		}
		@Override
		public void onInvalidated() {
			Spinner.this.native_setAdapter(widget, getAdapter());
		}
	}

	@Override
	void layout(int delta, boolean animate) {}

	public Context getPopupContext() {
		return popupContext != null ? popupContext : getContext();
	}

	public Drawable getPopupBackground() {
		return popupBackground;
	}

	public void setPopupBackgroundDrawable(Drawable drawable) {
		popupBackground = drawable;
	}

	public void setPopupBackgroundResource(int resId) {
		popupBackground = resId != 0 ? getContext().getDrawable(resId) : null;
	}

	public CharSequence getPrompt() {
		return prompt;
	}

	public void setPrompt(CharSequence prompt) {
		this.prompt = prompt;
	}

	public void setPromptId(int resId) {
		prompt = getContext().getString(resId);
	}

	public int getGravity() {
		return gravity;
	}

	public void setGravity(int gravity) {
		this.gravity = gravity;
	}

	public int getDropDownWidth() {
		return dropDownWidth;
	}

	public void setDropDownWidth(int dropDownWidth) {
		this.dropDownWidth = dropDownWidth;
	}

	public int getDropDownHorizontalOffset() {
		return dropDownHorizontalOffset;
	}

	public void setDropDownHorizontalOffset(int offset) {
		dropDownHorizontalOffset = offset;
	}

	public int getDropDownVerticalOffset() {
		return dropDownVerticalOffset;
	}

	public void setDropDownVerticalOffset(int offset) {
		dropDownVerticalOffset = offset;
	}

	public void setOnItemClickListener(AdapterView.OnItemClickListener listener) {
		itemClickListener = listener;
	}

	/* Dialog-mode selection callback (the native combo box
	 * uses dropdown mode; this implements the stored-state
	 * path AOSP's dialog mode uses). */
	public void onClick(DialogInterface dialog, int which) {
		setSelection(which);
		if (itemClickListener != null)
			itemClickListener.onItemClick(this, getSelectedView(), which,
				getItemIdAtPosition(which));
		if (dialog != null)
			dialog.dismiss();
	}

	@Override
	public boolean performClick() {
		super.performClick();
		// The native combo pops its own list on touch; a
		// programmatic click is consumed the same way.
		return true;
	}

	@Override
	public void setEnabled(boolean enabled) {
		super.setEnabled(enabled);
	}

	@Override
	public int getBaseline() {
		// The native combo has no text view to take a
		// baseline from.
		return -1;
	}

	// ATL View declares no accessibility-class-name hook;
	// kept for SDK signature parity.
	public CharSequence getAccessibilityClassName() {
		return Spinner.class.getName();
	}

	// No supertype declares onResolvePointerIcon in ATL;
	// the default pointer is correct for a combo box.
	public PointerIcon onResolvePointerIcon(MotionEvent event, int pointerIndex) {
		return null;
	}

	@Override
	protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
		super.onLayout(changed, left, top, right, bottom);
	}

	@Override
	protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
		super.onMeasure(widthMeasureSpec, heightMeasureSpec);
	}

	// ATL View declares no attach hooks; kept for parity.
	protected void onDetachedFromWindow() {
	}

	// Hierarchy state saving is not implemented in ATL yet
	// (AbsSavedState is an empty stub); parity only.
	public Parcelable onSaveInstanceState() {
		return null;
	}

	public void onRestoreInstanceState(Parcelable state) {
	}
}
