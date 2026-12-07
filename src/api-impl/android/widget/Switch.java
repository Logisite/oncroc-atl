package android.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.util.AttributeSet;
import android.view.MotionEvent;
import com.android.internal.R;

/* Rendering comes from the native side: CompoundButton's
 * constructor builds a label plus a real GtkSwitch, so this
 * class owns the Switch-specific API state (on/off text,
 * thumb and track drawables and tints, metrics) the way
 * AOSP's Switch does, while pixels and touch stay with GTK. */
public class Switch extends CompoundButton {

	private CharSequence textOn = "ON";
	private CharSequence textOff = "OFF";
	private Drawable thumbDrawable;
	private Drawable trackDrawable;
	private ColorStateList thumbTintList;
	private ColorStateList trackTintList;
	private PorterDuff.Mode thumbTintMode;
	private PorterDuff.Mode trackTintMode;
	private BlendMode thumbTintBlendMode;
	private BlendMode trackTintBlendMode;
	private int switchMinWidth;
	private int switchPadding;
	private int thumbTextPadding;
	private boolean splitTrack;
	private boolean showText = true;
	private int switchTextAppearance;
	private Typeface switchTypeface;
	private int switchTypefaceStyle;

	public Switch(Context context) {
		super(context);
	}

	public Switch(Context context, AttributeSet attributeSet) {
		super(context, attributeSet);
	}

	public Switch(Context context, AttributeSet attributeSet, int defStyleAttr) {
		super(context, attributeSet, defStyleAttr);
	}

	public Switch(Context context, AttributeSet attributeSet, int defStyleAttr, int defStyleRes) {
		super(context, attributeSet, defStyleAttr, defStyleRes);
		TypedArray typedArray = context.obtainStyledAttributes(
		    attributeSet, R.styleable.Switch, defStyleAttr, defStyleRes);
		if (typedArray.hasValue(R.styleable.Switch_textOn))
			textOn = typedArray.getString(R.styleable.Switch_textOn);
		if (typedArray.hasValue(R.styleable.Switch_textOff))
			textOff = typedArray.getString(R.styleable.Switch_textOff);
		showText = typedArray.getBoolean(R.styleable.Switch_showText, showText);
		splitTrack = typedArray.getBoolean(R.styleable.Switch_splitTrack, splitTrack);
		switchMinWidth = typedArray.getDimensionPixelSize(
			R.styleable.Switch_switchMinWidth, switchMinWidth);
		switchPadding = typedArray.getDimensionPixelSize(
			R.styleable.Switch_switchPadding, switchPadding);
		thumbTextPadding = typedArray.getDimensionPixelSize(
			R.styleable.Switch_thumbTextPadding, thumbTextPadding);
		switchTextAppearance = typedArray.getResourceId(
			R.styleable.Switch_switchTextAppearance, 0);
		Drawable thumb = typedArray.getDrawable(R.styleable.Switch_thumb);
		if (thumb != null)
			thumbDrawable = thumb;
		Drawable track = typedArray.getDrawable(R.styleable.Switch_track);
		if (track != null)
			trackDrawable = track;
		ColorStateList thumbTint = typedArray.getColorStateList(R.styleable.Switch_thumbTint);
		if (thumbTint != null)
			thumbTintList = thumbTint;
		ColorStateList trackTint = typedArray.getColorStateList(R.styleable.Switch_trackTint);
		if (trackTint != null)
			trackTintList = trackTint;
		typedArray.recycle();
	}

	@Override
	public CharSequence getAccessibilityClassName() {
		return Switch.class.getName();
	}

	@Override
	public int getCompoundPaddingLeft() {
		return super.getCompoundPaddingLeft();
	}

	@Override
	public int getCompoundPaddingRight() {
		return super.getCompoundPaddingRight();
	}

	public boolean getShowText() {
		return showText;
	}

	public boolean getSplitTrack() {
		return splitTrack;
	}

	public int getSwitchMinWidth() {
		return switchMinWidth;
	}

	public int getSwitchPadding() {
		return switchPadding;
	}

	public CharSequence getTextOff() {
		return textOff;
	}

	public CharSequence getTextOn() {
		return textOn;
	}

	public int getThumbTextPadding() {
		return thumbTextPadding;
	}

	public Drawable getThumbDrawable() {
		return thumbDrawable;
	}

	public Drawable getTrackDrawable() {
		return trackDrawable;
	}

	public ColorStateList getThumbTintList() {
		return thumbTintList;
	}

	public ColorStateList getTrackTintList() {
		return trackTintList;
	}

	public PorterDuff.Mode getThumbTintMode() {
		return thumbTintMode;
	}

	public PorterDuff.Mode getTrackTintMode() {
		return trackTintMode;
	}

	public BlendMode getThumbTintBlendMode() {
		return thumbTintBlendMode;
	}

	public BlendMode getTrackTintBlendMode() {
		return trackTintBlendMode;
	}

	public void setShowText(boolean showText) {
		this.showText = showText;
	}

	public void setSplitTrack(boolean splitTrack) {
		this.splitTrack = splitTrack;
	}

	public void setSwitchMinWidth(int switchMinWidth) {
		this.switchMinWidth = switchMinWidth;
	}

	public void setSwitchPadding(int switchPadding) {
		this.switchPadding = switchPadding;
	}

	public void setSwitchTextAppearance(Context context, int resId) {
		switchTextAppearance = resId;
	}

	public void setSwitchTypeface(Typeface typeface) {
		switchTypeface = typeface;
	}

	public void setSwitchTypeface(Typeface typeface, int style) {
		switchTypeface = typeface;
		switchTypefaceStyle = style;
	}

	public void setTextOff(CharSequence textOff) {
		this.textOff = textOff;
	}

	public void setTextOn(CharSequence textOn) {
		this.textOn = textOn;
	}

	public void setThumbTextPadding(int thumbTextPadding) {
		this.thumbTextPadding = thumbTextPadding;
	}

	public void setThumbDrawable(Drawable drawable) {
		thumbDrawable = drawable;
	}

	public void setTrackDrawable(Drawable drawable) {
		trackDrawable = drawable;
	}

	public void setThumbIcon(Icon icon) {
		thumbDrawable = icon != null ? icon.loadDrawable(getContext()) : null;
	}

	public void setTrackIcon(Icon icon) {
		trackDrawable = icon != null ? icon.loadDrawable(getContext()) : null;
	}

	public void setThumbResource(int resId) {
		thumbDrawable = resId != 0 ? getContext().getDrawable(resId) : null;
	}

	public void setTrackResource(int resId) {
		trackDrawable = resId != 0 ? getContext().getDrawable(resId) : null;
	}

	public void setThumbTintList(ColorStateList tint) {
		thumbTintList = tint;
	}

	public void setTrackTintList(ColorStateList tint) {
		trackTintList = tint;
	}

	public void setThumbTintMode(PorterDuff.Mode mode) {
		thumbTintMode = mode;
	}

	public void setTrackTintMode(PorterDuff.Mode mode) {
		trackTintMode = mode;
	}

	public void setThumbTintBlendMode(BlendMode mode) {
		thumbTintBlendMode = mode;
	}

	public void setTrackTintBlendMode(BlendMode mode) {
		trackTintBlendMode = mode;
	}

	// No supertype declares verifyDrawable in ATL's View;
	// kept for SDK signature parity.
	protected boolean verifyDrawable(Drawable who) {
		return who == thumbDrawable || who == trackDrawable;
	}

	// No supertype declares drawableHotspotChanged in ATL's
	// View either; kept for SDK signature parity.
	public void drawableHotspotChanged(float x, float y) {
		if (thumbDrawable != null)
			thumbDrawable.setHotspot(x, y);
		if (trackDrawable != null)
			trackDrawable.setHotspot(x, y);
	}

	@Override
	public void jumpDrawablesToCurrentState() {
		super.jumpDrawablesToCurrentState();
		if (thumbDrawable != null)
			thumbDrawable.jumpToCurrentState();
		if (trackDrawable != null)
			trackDrawable.jumpToCurrentState();
	}

	@Override
	protected void drawableStateChanged() {
		super.drawableStateChanged();
		for (Drawable d : new Drawable[] {thumbDrawable, trackDrawable}) {
			if (d != null && d.isStateful() && d.setState(getDrawableState()))
				invalidateDrawable(d);
		}
	}

	/* Draw/measure/layout/touch overrides exist for signature
	 * parity; the GtkSwitch child does the real work, so the
	 * Java side delegates to the superclass unchanged. */

	@Override
	public void draw(Canvas canvas) {
		super.draw(canvas);
	}

	@Override
	public void onDraw(Canvas canvas) {
		super.onDraw(canvas);
	}

	@Override
	protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
		super.onMeasure(widthMeasureSpec, heightMeasureSpec);
	}

	@Override
	protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
		super.onLayout(changed, left, top, right, bottom);
	}

	@Override
	public boolean onTouchEvent(MotionEvent event) {
		return super.onTouchEvent(event);
	}
}
