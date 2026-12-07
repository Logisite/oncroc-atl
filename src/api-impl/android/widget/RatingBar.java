package android.widget;

import android.atl.annotation.Export;
import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.MotionEvent;
import com.android.internal.R;

/* A star rating over the ProgressBar fraction machinery:
 * progress units are steps, so max = numStars/stepSize and
 * progress = rating/stepSize, the same scaling AOSP uses.
 * Touch maps the pointer x position across the measured
 * width to a quantized rating, again like AOSP; indicator
 * mode stores the flag and drops focusability/clickability
 * so the native widget stops consuming touches. */
public class RatingBar extends AbsSeekBar {

	/** Listener for rating changes. */
	public interface OnRatingBarChangeListener {
		@Export
		void onRatingChanged(RatingBar ratingBar, float rating, boolean fromUser);
	}

	private int numStars = 5;
	private float stepSize = 0.5f;
	private float rating = 0.0f;
	private boolean isIndicator = false;
	private OnRatingBarChangeListener listener;

	public RatingBar(Context context) {
		this(context, null);
	}

	public RatingBar(Context context, AttributeSet attributeSet) {
		super(context, attributeSet);
		applyAttributes(context, attributeSet, 0, 0);
	}

	public RatingBar(Context context, AttributeSet attributeSet, int defStyleAttr) {
		super(context, attributeSet, defStyleAttr);
		applyAttributes(context, attributeSet, defStyleAttr, 0);
	}

	public RatingBar(Context context, AttributeSet attributeSet, int defStyleAttr, int defStyleRes) {
		super(context, attributeSet, defStyleAttr, defStyleRes);
		applyAttributes(context, attributeSet, defStyleAttr, defStyleRes);
	}

	private void applyAttributes(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
		TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.RatingBar, defStyleAttr, defStyleRes);
		numStars = a.getInt(R.styleable.RatingBar_numStars, numStars);
		stepSize = a.getFloat(R.styleable.RatingBar_stepSize, stepSize);
		if (stepSize <= 0)
			stepSize = 0.5f;
		isIndicator = a.getBoolean(R.styleable.RatingBar_isIndicator, isIndicator);
		float initialRating = a.getFloat(R.styleable.RatingBar_rating, 0.0f);
		a.recycle();
		syncProgressRange();
		setRatingInternal(initialRating, false);
		if (isIndicator) {
			setFocusable(false);
			setClickable(false);
		}
	}

	private int progressUnitsFor(float stars) {
		return Math.round(stars / stepSize);
	}

	private void syncProgressRange() {
		int units = Math.max(1, progressUnitsFor(numStars));
		super.setMax(units);
		super.setProgress(Math.min(progressUnitsFor(rating), units));
	}

	private float quantize(float value) {
		float clamped = Math.max(0.0f, Math.min(value, numStars));
		float quantized = progressUnitsFor(clamped) * stepSize;
		return Math.min(quantized, numStars);
	}

	private void setRatingInternal(float value, boolean fromUser) {
		float newRating = quantize(value);
		boolean changed = newRating != rating;
		rating = newRating;
		super.setProgress(progressUnitsFor(rating));
		if (changed && listener != null)
			listener.onRatingChanged(this, rating, fromUser);
	}

	@Override
	public CharSequence getAccessibilityClassName() {
		return RatingBar.class.getName();
	}

	public float getRating() {
		return rating;
	}

	public void setRating(float rating) {
		setRatingInternal(rating, false);
	}

	@Override
	public void setProgress(int progress) {
		setRatingInternal(progress * stepSize, false);
	}

	public int getNumStars() {
		return numStars;
	}

	public void setNumStars(int numStars) {
		this.numStars = numStars;
		syncProgressRange();
	}

	public float getStepSize() {
		return stepSize;
	}

	public void setStepSize(float stepSize) {
		if (stepSize <= 0)
			return;
		this.stepSize = stepSize;
		syncProgressRange();
	}

	public boolean isIndicator() {
		return isIndicator;
	}

	public void setIsIndicator(boolean isIndicator) {
		this.isIndicator = isIndicator;
		setFocusable(!isIndicator);
		setClickable(!isIndicator);
	}

	public void setOnRatingBarChangeListener(OnRatingBarChangeListener listener) {
		this.listener = listener;
	}

	public OnRatingBarChangeListener getOnRatingBarChangeListener() {
		return listener;
	}

	/* The range is derived from numStars/stepSize; a direct
	 * setMax from app code has nothing meaningful to set. */
	@Override
	public synchronized void setMax(int max) {
	}

	@Override
	protected synchronized void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
		super.onMeasure(widthMeasureSpec, heightMeasureSpec);
	}

	@Override
	public boolean onTouchEvent(MotionEvent event) {
		if (isIndicator)
			return false;
		int action = event.getAction();
		if (action == MotionEvent.ACTION_DOWN
		        || action == MotionEvent.ACTION_MOVE
		        || action == MotionEvent.ACTION_UP) {
			int width = getWidth();
			if (width > 0) {
				float fraction = event.getX() / (float) width;
				setRatingInternal(fraction * numStars, true);
			}
			return true;
		}
		return super.onTouchEvent(event);
	}
}
