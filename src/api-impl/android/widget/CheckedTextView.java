package android.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.Gravity;
import com.android.internal.R;

/* TextView with a check mark, for choice-mode list rows.
 * AOSP draws the check mark in reserved space beside the
 * text; ATL's TextView renders through a native label whose
 * only drawable slots are the compound drawables, so the
 * mark occupies the checkMarkGravity slot (end by default)
 * while checked. The app's own compound drawables are
 * recorded on every setCompoundDrawables call and restored
 * around the mark, so toggling never loses them. Tint and
 * mode state is kept like AOSP; tinting itself is left to
 * the drawable, as with Switch thumb/track. */
public class CheckedTextView extends TextView implements Checkable {

	private static final int[] CHECKED_STATE_SET = {R.attr.state_checked};

	private boolean checked;
	private Drawable checkMarkDrawable;
	private ColorStateList checkMarkTintList;
	private PorterDuff.Mode checkMarkTintMode;
	private BlendMode checkMarkTintBlendMode;
	private int checkMarkGravity = Gravity.END | Gravity.CENTER_VERTICAL;

	// The app's compound drawables, as last handed to
	// setCompoundDrawables; the check mark is merged in.
	private Drawable appLeft;
	private Drawable appTop;
	private Drawable appRight;
	private Drawable appBottom;

	public CheckedTextView(Context context) {
		this(context, null, 0, 0);
	}

	public CheckedTextView(Context context, AttributeSet attributeSet) {
		this(context, attributeSet, 0, 0);
	}

	public CheckedTextView(Context context, AttributeSet attributeSet, int defStyleAttr) {
		this(context, attributeSet, defStyleAttr, 0);
	}

	public CheckedTextView(Context context, AttributeSet attributeSet, int defStyleAttr, int defStyleRes) {
		super(context, attributeSet, defStyleAttr, defStyleRes);
		TypedArray a = context.obtainStyledAttributes(
		    attributeSet, R.styleable.CheckedTextView, defStyleAttr, defStyleRes);
		Drawable mark = a.getDrawable(R.styleable.CheckedTextView_checkMark);
		if (mark != null)
			checkMarkDrawable = mark;
		checkMarkGravity = a.getInt(R.styleable.CheckedTextView_checkMarkGravity, checkMarkGravity);
		ColorStateList tint = a.getColorStateList(R.styleable.CheckedTextView_checkMarkTint);
		if (tint != null)
			checkMarkTintList = tint;
		int tintMode = a.getInt(R.styleable.CheckedTextView_checkMarkTintMode, -1);
		if (tintMode >= 0 && tintMode < PorterDuff.Mode.values().length)
			checkMarkTintMode = PorterDuff.Mode.values()[tintMode];
		checked = a.getBoolean(R.styleable.CheckedTextView_checked, false);
		a.recycle();
		applyCompoundDrawables();
	}

	@Override
	public CharSequence getAccessibilityClassName() {
		return CheckedTextView.class.getName();
	}

	@Override
	public boolean isChecked() {
		return checked;
	}

	@Override
	public void setChecked(boolean checked) {
		if (this.checked == checked)
			return;
		this.checked = checked;
		refreshDrawableState();
		applyCompoundDrawables();
		invalidate();
	}

	public void toggle() {
		setChecked(!checked);
	}

	public Drawable getCheckMarkDrawable() {
		return checkMarkDrawable;
	}

	public void setCheckMarkDrawable(Drawable drawable) {
		checkMarkDrawable = drawable;
		applyCompoundDrawables();
	}

	public void setCheckMarkDrawable(int resId) {
		checkMarkDrawable = resId != 0 ? getContext().getDrawable(resId) : null;
		applyCompoundDrawables();
	}

	public ColorStateList getCheckMarkTintList() {
		return checkMarkTintList;
	}

	public void setCheckMarkTintList(ColorStateList tint) {
		checkMarkTintList = tint;
	}

	public PorterDuff.Mode getCheckMarkTintMode() {
		return checkMarkTintMode;
	}

	public void setCheckMarkTintMode(PorterDuff.Mode mode) {
		checkMarkTintMode = mode;
	}

	public BlendMode getCheckMarkTintBlendMode() {
		return checkMarkTintBlendMode;
	}

	public void setCheckMarkTintBlendMode(BlendMode mode) {
		checkMarkTintBlendMode = mode;
	}

	@Override
	public void setCompoundDrawables(Drawable left, Drawable top, Drawable right, Drawable bottom) {
		appLeft = left;
		appTop = top;
		appRight = right;
		appBottom = bottom;
		applyCompoundDrawables();
	}

	private void applyCompoundDrawables() {
		Drawable left = appLeft;
		Drawable right = appRight;
		if (checked && checkMarkDrawable != null && getVisibility() == VISIBLE) {
			if ((checkMarkGravity & Gravity.START) != 0)
				left = checkMarkDrawable;
			else
				right = checkMarkDrawable;
		}
		super.setCompoundDrawables(left, appTop, right, appBottom);
	}

	@Override
	public void setVisibility(int visibility) {
		super.setVisibility(visibility);
		applyCompoundDrawables();
	}

	// No supertype declares verifyDrawable in ATL; kept for
	// SDK signature parity.
	protected boolean verifyDrawable(Drawable who) {
		return who == checkMarkDrawable;
	}

	@Override
	protected int[] onCreateDrawableState(int extraSpace) {
		int[] state = super.onCreateDrawableState(extraSpace + 1);
		if (checked)
			mergeDrawableStates(state, CHECKED_STATE_SET);
		return state;
	}

	@Override
	protected void drawableStateChanged() {
		super.drawableStateChanged();
		if (checkMarkDrawable != null && checkMarkDrawable.isStateful()
		        && checkMarkDrawable.setState(getDrawableState()))
			invalidateDrawable(checkMarkDrawable);
	}

	// No supertype declares drawableHotspotChanged in ATL.
	public void drawableHotspotChanged(float x, float y) {
		if (checkMarkDrawable != null)
			checkMarkDrawable.setHotspot(x, y);
	}

	@Override
	public void jumpDrawablesToCurrentState() {
		super.jumpDrawablesToCurrentState();
		if (checkMarkDrawable != null)
			checkMarkDrawable.jumpToCurrentState();
	}

	// No supertype declares onRtlPropertiesChanged in ATL.
	public void onRtlPropertiesChanged(int layoutDirection) {
		applyCompoundDrawables();
	}

	@Override
	public void onDraw(Canvas canvas) {
		super.onDraw(canvas);
	}

	// View hierarchy state saving is not implemented in ATL
	// yet (AbsSavedState is an empty stub and View declares
	// no save/restore hooks), so there is no checked-state
	// snapshot to take or restore. The methods stay for SDK
	// signature parity; see the widget parity ticket.
	public Parcelable onSaveInstanceState() {
		return null;
	}

	public void onRestoreInstanceState(Parcelable state) {
	}
}
