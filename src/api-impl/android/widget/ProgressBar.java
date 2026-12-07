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
import android.view.View;
import android.view.animation.AnimationUtils;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;

/* Determinate/indeterminate bar over a native GtkProgressBar.
 * Java keeps the range state (min/max/progress/secondary)
 * and maps it to a 0..1 fraction for the native widget;
 * tint state for the four drawable layers is stored like
 * AOSP stores it (applying tints needs native CSS work and
 * is not done here). */
public class ProgressBar extends View {

	protected int max = 100;
	protected int min = 0;
	protected int progress = 0;
	private int secondaryProgress = 0;
	private boolean indeterminate = false;
	private Drawable indeterminateDrawable;
	private Drawable progressDrawable = new Drawable();
	private Interpolator interpolator = new LinearInterpolator();
	private int maxWidth = -1;
	private int maxHeight = -1;
	private int minWidth = -1;
	private int minHeight = -1;
	private CharSequence stateDescription;

	/* Per-layer tint state: indeterminate, progress,
	 * secondary progress, and the progress background. */
	private static class Tint {
		ColorStateList list;
		PorterDuff.Mode mode;
		BlendMode blendMode;
	}

	private final Tint indeterminateTint = new Tint();
	private final Tint progressTint = new Tint();
	private final Tint secondaryProgressTint = new Tint();
	private final Tint progressBackgroundTint = new Tint();

	public ProgressBar(Context context, AttributeSet attrs, int defStyle) {
		this(context, attrs, defStyle, 0);
	}

	public ProgressBar(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
		super(context, attrs, defStyleAttr, defStyleRes);
		haveCustomMeasure = false;
		TypedArray a = context.obtainStyledAttributes(attrs, com.android.internal.R.styleable.ProgressBar, defStyleAttr, defStyleRes);
		setIndeterminateDrawable(a.getDrawable(com.android.internal.R.styleable.ProgressBar_indeterminateDrawable));
		Drawable progressDrawable = a.getDrawable(com.android.internal.R.styleable.ProgressBar_progressDrawable);
		if (progressDrawable != null)
			setProgressDrawable(progressDrawable);
		indeterminate = a.getBoolean(com.android.internal.R.styleable.ProgressBar_indeterminate, false)
		             || a.getBoolean(com.android.internal.R.styleable.ProgressBar_indeterminateOnly, false);
		native_setIndeterminate(indeterminate);
		max = a.getInt(com.android.internal.R.styleable.ProgressBar_max, max);
		min = a.getInt(com.android.internal.R.styleable.ProgressBar_min, min);
		progress = a.getInt(com.android.internal.R.styleable.ProgressBar_progress, progress);
		secondaryProgress = a.getInt(com.android.internal.R.styleable.ProgressBar_secondaryProgress, secondaryProgress);
		clampProgress();
		clampSecondaryProgress();
		native_setProgress(widget, fraction());
		ColorStateList indTint = a.getColorStateList(com.android.internal.R.styleable.ProgressBar_indeterminateTint);
		if (indTint != null)
			indeterminateTint.list = indTint;
		ColorStateList bgTint = a.getColorStateList(com.android.internal.R.styleable.ProgressBar_progressBackgroundTint);
		if (bgTint != null)
			progressBackgroundTint.list = bgTint;
		/* FIXME hack: NewPipe expects this to not be null, but for some reason it is */
		if (indeterminateDrawable == null)
			indeterminateDrawable = new Drawable() {
				@Override
				public void draw(Canvas canvas) {
					// TODO Auto-generated method stub
					throw new UnsupportedOperationException("Unimplemented method 'draw'");
				}
			};
		a.recycle();
	}

	public ProgressBar(Context context, AttributeSet attrs) {
		this(context, attrs, 0);
	}

	public ProgressBar(Context context) {
		this(context, null, 0);
	}

	@Override
	protected native long native_constructor(Context context, AttributeSet attrs);
	protected native void native_setProgress(long widget, float fraction);

	private float fraction() {
		int range = max - min;
		if (range <= 0)
			return 0.0f;
		float f = (progress - min) / (float) range;
		return Math.max(0.0f, Math.min(1.0f, f));
	}

	private void clampProgress() {
		if (progress > max)
			progress = max;
		else if (progress < min)
			progress = min;
	}

	private void clampSecondaryProgress() {
		if (secondaryProgress > max)
			secondaryProgress = max;
		else if (secondaryProgress < min)
			secondaryProgress = min;
	}

	public synchronized boolean isIndeterminate() {
		return indeterminate;
	}

	public synchronized void setIndeterminate(boolean indeterminate) {
		this.indeterminate = indeterminate;
		native_setIndeterminate(indeterminate);
	}

	/* The native bar animates itself while indeterminate. */
	public boolean isAnimating() {
		return indeterminate;
	}

	public Drawable getProgressDrawable() {
		return progressDrawable;
	}

	public Drawable getIndeterminateDrawable() {
		return indeterminateDrawable;
	}

	public Drawable getCurrentDrawable() {
		return indeterminate ? indeterminateDrawable : progressDrawable;
	}

	public synchronized void setMax(int max) {
		this.max = max;
		clampProgress();
		clampSecondaryProgress();
		native_setProgress(widget, fraction());
	}

	public synchronized int getMax() {
		return max;
	}

	public synchronized void setMin(int min) {
		this.min = min;
		clampProgress();
		clampSecondaryProgress();
		native_setProgress(widget, fraction());
	}

	public synchronized int getMin() {
		return min;
	}

	public synchronized void setProgress(int progress) {
		this.progress = progress;
		clampProgress();
		native_setProgress(widget, fraction());
	}

	public void setProgress(int progress, boolean animate) {
		setProgress(progress);
	}

	public synchronized void setSecondaryProgress(int secondaryProgress) {
		this.secondaryProgress = secondaryProgress;
		clampSecondaryProgress();
	}

	public synchronized int getProgress() {
		return progress;
	}

	public synchronized int getSecondaryProgress() {
		return secondaryProgress;
	}

	public void setIndeterminateDrawable(Drawable indeterminateDrawable) {
		this.indeterminateDrawable = indeterminateDrawable;
	}

	public void setProgressDrawable(Drawable progressDrawable) {
		this.progressDrawable = progressDrawable;
	}

	/* Tiled variants wrap the drawable in AOSP; the native
	 * bar tiles its own rendering, so storage is the same. */
	public void setIndeterminateDrawableTiled(Drawable drawable) {
		setIndeterminateDrawable(drawable);
	}

	public void setProgressDrawableTiled(Drawable drawable) {
		setProgressDrawable(drawable);
	}

	public native void native_setIndeterminate(boolean indeterminate);

	public final synchronized void incrementProgressBy(int diff) {
		setProgress(progress + diff);
	}

	public final synchronized void incrementSecondaryProgressBy(int diff) {
		setSecondaryProgress(secondaryProgress + diff);
	}

	public Interpolator getInterpolator() {
		return interpolator;
	}

	public void setInterpolator(Interpolator interpolator) {
		this.interpolator = interpolator;
	}

	public void setInterpolator(Context context, int resId) {
		interpolator = AnimationUtils.loadInterpolator(context, resId);
	}

	public int getMaxWidth() {
		return maxWidth;
	}

	public void setMaxWidth(int maxWidth) {
		this.maxWidth = maxWidth;
	}

	public int getMaxHeight() {
		return maxHeight;
	}

	public void setMaxHeight(int maxHeight) {
		this.maxHeight = maxHeight;
	}

	public int getMinWidth() {
		return minWidth;
	}

	public void setMinWidth(int minWidth) {
		this.minWidth = minWidth;
	}

	public int getMinHeight() {
		return minHeight;
	}

	public void setMinHeight(int minHeight) {
		this.minHeight = minHeight;
	}

	// ATL View may not declare this hook; kept for parity.
	public CharSequence getAccessibilityClassName() {
		return ProgressBar.class.getName();
	}

	public void setStateDescription(CharSequence stateDescription) {
		this.stateDescription = stateDescription;
	}

	public ColorStateList getIndeterminateTintList() {
		return indeterminateTint.list;
	}

	public void setIndeterminateTintList(ColorStateList tint) {
		indeterminateTint.list = tint;
	}

	public PorterDuff.Mode getIndeterminateTintMode() {
		return indeterminateTint.mode;
	}

	public void setIndeterminateTintMode(PorterDuff.Mode tintMode) {
		indeterminateTint.mode = tintMode;
	}

	public BlendMode getIndeterminateTintBlendMode() {
		return indeterminateTint.blendMode;
	}

	public void setIndeterminateTintBlendMode(BlendMode blendMode) {
		indeterminateTint.blendMode = blendMode;
	}

	public ColorStateList getProgressTintList() {
		return progressTint.list;
	}

	public void setProgressTintList(ColorStateList tint) {
		progressTint.list = tint;
	}

	public PorterDuff.Mode getProgressTintMode() {
		return progressTint.mode;
	}

	public void setProgressTintMode(PorterDuff.Mode tintMode) {
		progressTint.mode = tintMode;
	}

	public BlendMode getProgressTintBlendMode() {
		return progressTint.blendMode;
	}

	public void setProgressTintBlendMode(BlendMode blendMode) {
		progressTint.blendMode = blendMode;
	}

	public ColorStateList getSecondaryProgressTintList() {
		return secondaryProgressTint.list;
	}

	public void setSecondaryProgressTintList(ColorStateList tint) {
		secondaryProgressTint.list = tint;
	}

	public PorterDuff.Mode getSecondaryProgressTintMode() {
		return secondaryProgressTint.mode;
	}

	public void setSecondaryProgressTintMode(PorterDuff.Mode tintMode) {
		secondaryProgressTint.mode = tintMode;
	}

	public BlendMode getSecondaryProgressTintBlendMode() {
		return secondaryProgressTint.blendMode;
	}

	public void setSecondaryProgressTintBlendMode(BlendMode blendMode) {
		secondaryProgressTint.blendMode = blendMode;
	}

	public ColorStateList getProgressBackgroundTintList() {
		return progressBackgroundTint.list;
	}

	public void setProgressBackgroundTintList(ColorStateList tint) {
		progressBackgroundTint.list = tint;
	}

	public PorterDuff.Mode getProgressBackgroundTintMode() {
		return progressBackgroundTint.mode;
	}

	public void setProgressBackgroundTintMode(PorterDuff.Mode tintMode) {
		progressBackgroundTint.mode = tintMode;
	}

	public BlendMode getProgressBackgroundTintBlendMode() {
		return progressBackgroundTint.blendMode;
	}

	public void setProgressBackgroundTintBlendMode(BlendMode blendMode) {
		progressBackgroundTint.blendMode = blendMode;
	}

	// No supertype declares verifyDrawable in ATL; kept for
	// SDK signature parity.
	protected boolean verifyDrawable(Drawable who) {
		return who == progressDrawable || who == indeterminateDrawable;
	}

	@Override
	protected void drawableStateChanged() {
		super.drawableStateChanged();
		for (Drawable d : new Drawable[] {progressDrawable, indeterminateDrawable}) {
			if (d != null && d.isStateful() && d.setState(getDrawableState()))
				invalidateDrawable(d);
		}
	}

	// No supertype declares drawableHotspotChanged in ATL.
	public void drawableHotspotChanged(float x, float y) {
		if (progressDrawable != null)
			progressDrawable.setHotspot(x, y);
		if (indeterminateDrawable != null)
			indeterminateDrawable.setHotspot(x, y);
	}

	@Override
	public void jumpDrawablesToCurrentState() {
		super.jumpDrawablesToCurrentState();
		if (progressDrawable != null)
			progressDrawable.jumpToCurrentState();
		if (indeterminateDrawable != null)
			indeterminateDrawable.jumpToCurrentState();
	}

	@Override
	public void invalidateDrawable(Drawable drawable) {
		super.invalidateDrawable(drawable);
	}

	@Override
	public void postInvalidate() {
		super.postInvalidate();
	}

	/* Measure/draw/size/attach overrides delegate to the
	 * native widget's own handling, as elsewhere in ATL. */

	@Override
	public synchronized void onDraw(Canvas canvas) {
		super.onDraw(canvas);
	}

	@Override
	protected synchronized void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
		super.onMeasure(widthMeasureSpec, heightMeasureSpec);
	}

	@Override
	protected void onSizeChanged(int w, int h, int oldw, int oldh) {
		super.onSizeChanged(w, h, oldw, oldh);
	}

	// ATL View declares no attach hooks; kept for parity.
	protected void onAttachedToWindow() {
	}

	protected void onDetachedFromWindow() {
	}

	// No supertype declares onVisibilityAggregated in ATL.
	public void onVisibilityAggregated(boolean isVisible) {
	}

	// View hierarchy state saving is not implemented in ATL
	// yet (AbsSavedState is an empty stub), so there is no
	// progress snapshot to take or restore. The methods stay
	// for SDK signature parity.
	public Parcelable onSaveInstanceState() {
		return null;
	}

	public void onRestoreInstanceState(Parcelable state) {
	}
}
