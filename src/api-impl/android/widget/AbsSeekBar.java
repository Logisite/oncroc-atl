package android.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import java.util.List;

/* State holder for the seek-bar family. ATL renders these
 * widgets natively (GtkScale for SeekBar, a determinate
 * GtkProgressBar below that), so this class keeps the API
 * state AOSP keeps - thumb, tick marks, tints, split-track,
 * key increment - and forwards drawable state to the thumb
 * and tick-mark drawables. The minimum is stored for API
 * compatibility; ProgressBar's fraction mapping still
 * assumes a zero minimum (see the widget parity ticket). */
public abstract class AbsSeekBar extends ProgressBar {

	private Drawable thumb;
	private Drawable tickMark;
	private ColorStateList thumbTintList;
	private ColorStateList tickMarkTintList;
	private PorterDuff.Mode thumbTintMode;
	private PorterDuff.Mode tickMarkTintMode;
	private BlendMode thumbTintBlendMode;
	private BlendMode tickMarkTintBlendMode;
	private boolean splitTrack;
	private int thumbOffset;
	private int keyProgressIncrement = 1;
	private int min;

	public AbsSeekBar(Context context) {
		super(context);
	}

	public AbsSeekBar(Context context, AttributeSet attributeSet) {
		super(context, attributeSet);
	}

	public AbsSeekBar(Context context, AttributeSet attributeSet, int defStyleAttr) {
		super(context, attributeSet, defStyleAttr);
	}

	public AbsSeekBar(Context context, AttributeSet attributeSet, int defStyleAttr, int defStyleRes) {
		super(context, attributeSet, defStyleAttr);
	}

	// ATL View declares no accessibility-class-name hook;
	// kept for SDK signature parity.
	public CharSequence getAccessibilityClassName() {
		return AbsSeekBar.class.getName();
	}

	public Drawable getThumb() {
		return thumb;
	}

	public void setThumb(Drawable thumb) {
		this.thumb = thumb;
	}

	public ColorStateList getThumbTintList() {
		return thumbTintList;
	}

	public void setThumbTintList(ColorStateList tint) {
		thumbTintList = tint;
	}

	public PorterDuff.Mode getThumbTintMode() {
		return thumbTintMode;
	}

	public void setThumbTintMode(PorterDuff.Mode mode) {
		thumbTintMode = mode;
	}

	public BlendMode getThumbTintBlendMode() {
		return thumbTintBlendMode;
	}

	public void setThumbTintBlendMode(BlendMode mode) {
		thumbTintBlendMode = mode;
	}

	public Drawable getTickMark() {
		return tickMark;
	}

	public void setTickMark(Drawable tickMark) {
		this.tickMark = tickMark;
	}

	public ColorStateList getTickMarkTintList() {
		return tickMarkTintList;
	}

	public void setTickMarkTintList(ColorStateList tint) {
		tickMarkTintList = tint;
	}

	public PorterDuff.Mode getTickMarkTintMode() {
		return tickMarkTintMode;
	}

	public void setTickMarkTintMode(PorterDuff.Mode mode) {
		tickMarkTintMode = mode;
	}

	public BlendMode getTickMarkTintBlendMode() {
		return tickMarkTintBlendMode;
	}

	public void setTickMarkTintBlendMode(BlendMode mode) {
		tickMarkTintBlendMode = mode;
	}

	public boolean getSplitTrack() {
		return splitTrack;
	}

	public void setSplitTrack(boolean splitTrack) {
		this.splitTrack = splitTrack;
	}

	public int getThumbOffset() {
		return thumbOffset;
	}

	public void setThumbOffset(int thumbOffset) {
		this.thumbOffset = thumbOffset;
	}

	public int getKeyProgressIncrement() {
		return keyProgressIncrement;
	}

	public void setKeyProgressIncrement(int keyProgressIncrement) {
		this.keyProgressIncrement = keyProgressIncrement;
	}

	public void setMin(int min) {
		this.min = min;
	}

	@Override
	public synchronized void setMax(int max) {
		super.setMax(max);
	}

	// No supertype declares verifyDrawable in ATL either.
	protected boolean verifyDrawable(Drawable who) {
		return who == thumb || who == tickMark;
	}

	@Override
	protected void drawableStateChanged() {
		super.drawableStateChanged();
		for (Drawable d : new Drawable[] {thumb, tickMark}) {
			if (d != null && d.isStateful() && d.setState(getDrawableState()))
				invalidateDrawable(d);
		}
	}

	// No supertype declares drawableHotspotChanged in ATL.
	public void drawableHotspotChanged(float x, float y) {
		if (thumb != null)
			thumb.setHotspot(x, y);
		if (tickMark != null)
			tickMark.setHotspot(x, y);
	}

	@Override
	public void jumpDrawablesToCurrentState() {
		super.jumpDrawablesToCurrentState();
		if (thumb != null)
			thumb.jumpToCurrentState();
		if (tickMark != null)
			tickMark.jumpToCurrentState();
	}

	/* Measure/draw/layout/event overrides exist for SDK
	 * signature parity; the native widget does the real
	 * work, so these delegate unchanged. */

	@Override
	protected synchronized void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
		super.onMeasure(widthMeasureSpec, heightMeasureSpec);
	}

	@Override
	public synchronized void onDraw(Canvas canvas) {
		super.onDraw(canvas);
	}

	@Override
	protected void onSizeChanged(int w, int h, int oldw, int oldh) {
		super.onSizeChanged(w, h, oldw, oldh);
	}

	@Override
	public boolean onKeyDown(int keyCode, KeyEvent event) {
		return super.onKeyDown(keyCode, event);
	}

	@Override
	public boolean onTouchEvent(MotionEvent event) {
		return super.onTouchEvent(event);
	}

	// ATL View declares neither hook; kept for SDK parity.
	public void onRtlPropertiesChanged(int layoutDirection) {
	}

	public void setSystemGestureExclusionRects(List<android.graphics.Rect> rects) {
	}
}
