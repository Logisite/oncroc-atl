package android.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.os.Handler;
import android.util.AttributeSet;
import android.view.View;
import com.android.internal.R;
import java.util.Calendar;
import java.util.TimeZone;

/* Analog clock face. When dial/hand drawables are supplied
 * they are drawn (hands rotated about the centre); otherwise
 * the face, tick marks and hands are painted directly, the
 * way AOSP falls back when resources are missing. Ticks run
 * once a second while attached and visible, in the
 * configured time zone. Tint state is stored per layer;
 * applying tints to painted hands matches AOSP defaults
 * only loosely and is not done. */
public class AnalogClock extends View {

	private final Handler tickerHandler = new Handler();
	private final Runnable tickRunnable = new Runnable() {
		public void run() {
			invalidate();
			scheduleNextTick();
		}
	};

	private Drawable dial;
	private Drawable hourHand;
	private Drawable minuteHand;
	private Drawable secondHand;

	private ColorStateList dialTintList;
	private BlendMode dialTintBlendMode;
	private ColorStateList hourHandTintList;
	private BlendMode hourHandTintBlendMode;
	private ColorStateList minuteHandTintList;
	private BlendMode minuteHandTintBlendMode;
	private ColorStateList secondHandTintList;
	private BlendMode secondHandTintBlendMode;

	private String timeZoneId;
	private boolean attached;
	private boolean aggregatedVisible = true;

	public AnalogClock(Context context) {
		this(context, null, 0, 0);
	}

	public AnalogClock(Context context, AttributeSet attributeSet) {
		this(context, attributeSet, 0, 0);
	}

	public AnalogClock(Context context, AttributeSet attributeSet, int defStyleAttr) {
		this(context, attributeSet, defStyleAttr, 0);
	}

	public AnalogClock(Context context, AttributeSet attributeSet, int defStyleAttr, int defStyleRes) {
		super(context, attributeSet, defStyleAttr, defStyleRes);
		TypedArray a = context.obtainStyledAttributes(
		    attributeSet, R.styleable.AnalogClock, defStyleAttr, defStyleRes);
		dial = a.getDrawable(R.styleable.AnalogClock_dial);
		dialTintList = a.getColorStateList(R.styleable.AnalogClock_dialTint);
		timeZoneId = a.getString(R.styleable.AnalogClock_timeZone);
		a.recycle();
	}

	private boolean tickingWanted() {
		return attached && aggregatedVisible && getVisibility() == VISIBLE;
	}

	private void updateTicker() {
		tickerHandler.removeCallbacks(tickRunnable);
		if (tickingWanted())
			scheduleNextTick();
	}

	private void scheduleNextTick() {
		long now = System.currentTimeMillis();
		long delay = 1000 - (now % 1000);
		tickerHandler.postDelayed(tickRunnable, delay);
	}

	private Calendar nowCalendar() {
		if (timeZoneId != null) {
			TimeZone zone = TimeZone.getTimeZone(timeZoneId);
			return Calendar.getInstance(zone);
		}
		return Calendar.getInstance();
	}

	public String getTimeZone() {
		return timeZoneId;
	}

	public void setTimeZone(String timeZone) {
		timeZoneId = timeZone;
		invalidate();
	}

	public void setDial(Icon icon) {
		dial = icon != null ? icon.loadDrawable(getContext()) : null;
		requestLayout();
		invalidate();
	}

	public void setHourHand(Icon icon) {
		hourHand = icon != null ? icon.loadDrawable(getContext()) : null;
		invalidate();
	}

	public void setMinuteHand(Icon icon) {
		minuteHand = icon != null ? icon.loadDrawable(getContext()) : null;
		invalidate();
	}

	public void setSecondHand(Icon icon) {
		secondHand = icon != null ? icon.loadDrawable(getContext()) : null;
		invalidate();
	}

	public ColorStateList getDialTintList() {
		return dialTintList;
	}

	public void setDialTintList(ColorStateList tint) {
		dialTintList = tint;
	}

	public BlendMode getDialTintBlendMode() {
		return dialTintBlendMode;
	}

	public void setDialTintBlendMode(BlendMode mode) {
		dialTintBlendMode = mode;
	}

	public ColorStateList getHourHandTintList() {
		return hourHandTintList;
	}

	public void setHourHandTintList(ColorStateList tint) {
		hourHandTintList = tint;
	}

	public BlendMode getHourHandTintBlendMode() {
		return hourHandTintBlendMode;
	}

	public void setHourHandTintBlendMode(BlendMode mode) {
		hourHandTintBlendMode = mode;
	}

	public ColorStateList getMinuteHandTintList() {
		return minuteHandTintList;
	}

	public void setMinuteHandTintList(ColorStateList tint) {
		minuteHandTintList = tint;
	}

	public BlendMode getMinuteHandTintBlendMode() {
		return minuteHandTintBlendMode;
	}

	public void setMinuteHandTintBlendMode(BlendMode mode) {
		minuteHandTintBlendMode = mode;
	}

	public ColorStateList getSecondHandTintList() {
		return secondHandTintList;
	}

	public void setSecondHandTintList(ColorStateList tint) {
		secondHandTintList = tint;
	}

	public BlendMode getSecondHandTintBlendMode() {
		return secondHandTintBlendMode;
	}

	public void setSecondHandTintBlendMode(BlendMode mode) {
		secondHandTintBlendMode = mode;
	}

	@Override
	protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
		int desired = 192;
		if (dial != null)
			desired = Math.max(dial.getIntrinsicWidth(), dial.getIntrinsicHeight());
		desired += getPaddingLeft() + getPaddingRight()
			+ getPaddingTop() + getPaddingBottom();
		setMeasuredDimension(
			resolveSize(desired, widthMeasureSpec),
			resolveSize(desired, heightMeasureSpec));
	}

	@Override
	protected void onSizeChanged(int w, int h, int oldw, int oldh) {
		super.onSizeChanged(w, h, oldw, oldh);
	}

	@Override
	public void onDraw(Canvas canvas) {
		super.onDraw(canvas);
		int availableW = getWidth() - getPaddingLeft() - getPaddingRight();
		int availableH = getHeight() - getPaddingTop() - getPaddingBottom();
		int diameter = Math.min(availableW, availableH);
		if (diameter <= 0)
			return;
		float cx = getPaddingLeft() + availableW / 2.0f;
		float cy = getPaddingTop() + availableH / 2.0f;
		float radius = diameter / 2.0f;

		if (dial != null) {
			int dw = dial.getIntrinsicWidth() > 0 ? dial.getIntrinsicWidth() : diameter;
			int dh = dial.getIntrinsicHeight() > 0 ? dial.getIntrinsicHeight() : diameter;
			dial.setBounds((int) (cx - dw / 2.0f), (int) (cy - dh / 2.0f),
				(int) (cx + dw / 2.0f), (int) (cy + dh / 2.0f));
			dial.draw(canvas);
		} else {
			Paint facePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
			facePaint.setStyle(Paint.Style.STROKE);
			facePaint.setColor(Color.BLACK);
			facePaint.setStrokeWidth(2.0f);
			canvas.drawCircle(cx, cy, radius - 1.0f, facePaint);
			facePaint.setStyle(Paint.Style.FILL);
			for (int i = 0; i < 12; i++) {
				double angle = Math.toRadians(i * 30.0);
				float inner = radius * 0.85f;
				float outer = radius * 0.95f;
				canvas.drawLine(
					cx + (float) (Math.sin(angle) * inner),
					cy - (float) (Math.cos(angle) * inner),
					cx + (float) (Math.sin(angle) * outer),
					cy - (float) (Math.cos(angle) * outer),
					facePaint);
			}
		}

		Calendar now = nowCalendar();
		float seconds = now.get(Calendar.SECOND);
		float minutes = now.get(Calendar.MINUTE) + seconds / 60.0f;
		float hours = (now.get(Calendar.HOUR) % 12) + minutes / 60.0f;

		drawHand(canvas, hourHand, hours * 30.0f, radius * 0.5f, radius * 0.08f, Color.BLACK, cx, cy);
		drawHand(canvas, minuteHand, minutes * 6.0f, radius * 0.75f, radius * 0.05f, Color.BLACK, cx, cy);
		drawHand(canvas, secondHand, seconds * 6.0f, radius * 0.85f, 1.5f, Color.RED, cx, cy);
	}

	private void drawHand(Canvas canvas, Drawable drawable, float degrees,
	                      float length, float width, int color, float cx, float cy) {
		if (drawable != null) {
			int w = drawable.getIntrinsicWidth() > 0
				? drawable.getIntrinsicWidth() : (int) (length * 2);
			int h = drawable.getIntrinsicHeight() > 0
				? drawable.getIntrinsicHeight() : (int) length;
			canvas.save();
			canvas.translate(cx, cy);
			canvas.rotate(degrees);
			drawable.setBounds(-w / 2, -h, w / 2, 0);
			drawable.draw(canvas);
			canvas.restore();
			return;
		}
		Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
		paint.setStyle(Paint.Style.STROKE);
		paint.setStrokeWidth(width);
		paint.setColor(color);
		paint.setStrokeCap(Paint.Cap.ROUND);
		double angle = Math.toRadians(degrees);
		canvas.drawLine(cx, cy,
			cx + (float) (Math.sin(angle) * length),
			cy - (float) (Math.cos(angle) * length), paint);
	}

	@Override
	public void onVisibilityAggregated(boolean isVisible) {
		super.onVisibilityAggregated(isVisible);
		aggregatedVisible = isVisible;
		updateTicker();
	}

	// ATL View declares no attach hooks; kept for parity.
	protected void onAttachedToWindow() {
		super.onAttachedToWindow();
		attached = true;
		updateTicker();
	}

	protected void onDetachedFromWindow() {
		attached = false;
		tickerHandler.removeCallbacks(tickRunnable);
		super.onDetachedFromWindow();
	}
}
