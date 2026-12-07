package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.os.Handler;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;
import com.android.internal.R;

/* Stopwatch/countdown label. The base is in elapsedRealtime
 * time, like AOSP, so setBase(SystemClock.elapsedRealtime())
 * is the idiomatic reset. A Handler tick fires once a
 * second while started and visible; formatting is mm:ss
 * (h:mm:ss past an hour) unless a format string supplies
 * its own %s seconds substitution. */
public class Chronometer extends TextView {

	public interface OnChronometerTickListener {
		void onChronometerTick(Chronometer chronometer);
	}

	private final Handler tickerHandler = new Handler();
	private final Runnable tickRunnable = new Runnable() {
		public void run() {
			tick();
			if (running && isVisibleForTicking())
				tickerHandler.postDelayed(this, 1000);
		}
	};

	private long base;
	private boolean countDown;
	private String format;
	private boolean running;
	private boolean windowVisible = true;
	private OnChronometerTickListener tickListener;

	public Chronometer(Context context) {
		this(context, null, 0, 0);
	}

	public Chronometer(Context context, AttributeSet attributeSet) {
		this(context, attributeSet, 0, 0);
	}

	public Chronometer(Context context, AttributeSet attributeSet, int defStyleAttr) {
		this(context, attributeSet, defStyleAttr, 0);
	}

	public Chronometer(Context context, AttributeSet attributeSet, int defStyleAttr, int defStyleRes) {
		super(context, attributeSet, defStyleAttr, defStyleRes);
		base = SystemClock.elapsedRealtime();

		TypedArray a = context.obtainStyledAttributes(
		    attributeSet, R.styleable.Chronometer, defStyleAttr, defStyleRes);
		countDown = a.getBoolean(R.styleable.Chronometer_countDown, false);
		format = a.getString(R.styleable.Chronometer_format);
		a.recycle();

		refreshText();
	}

	@Override
	public CharSequence getAccessibilityClassName() {
		return Chronometer.class.getName();
	}

	public long getBase() {
		return base;
	}

	public void setBase(long base) {
		this.base = base;
		refreshText();
	}

	public boolean isCountDown() {
		return countDown;
	}

	public void setCountDown(boolean countDown) {
		this.countDown = countDown;
		refreshText();
	}

	/** True once a running countdown has reached its base. */
	public boolean isTheFinalCountDown() {
		return countDown && (base - SystemClock.elapsedRealtime()) <= 0;
	}

	public String getFormat() {
		return format;
	}

	public void setFormat(String format) {
		this.format = format;
		refreshText();
	}

	public void setOnChronometerTickListener(OnChronometerTickListener listener) {
		tickListener = listener;
	}

	public OnChronometerTickListener getOnChronometerTickListener() {
		return tickListener;
	}

	/** Accessibility description is the current reading. */
	@Override
	public CharSequence getContentDescription() {
		return formatElapsedTime();
	}

	public void start() {
		if (running)
			return;
		running = true;
		if (isVisibleForTicking()) {
			tickerHandler.removeCallbacks(tickRunnable);
			tickerHandler.post(tickRunnable);
		}
	}

	public void stop() {
		running = false;
		tickerHandler.removeCallbacks(tickRunnable);
	}

	private boolean isVisibleForTicking() {
		return windowVisible && getVisibility() == VISIBLE;
	}

	private void tick() {
		refreshText();
		if (tickListener != null)
			tickListener.onChronometerTick(this);
	}

	private long displaySeconds() {
		long now = SystemClock.elapsedRealtime();
		return countDown ? (base - now) / 1000 : (now - base) / 1000;
	}

	private String formatElapsedTime() {
		long seconds = displaySeconds();
		if (format != null) {
			try {
				return String.format(format, seconds);
			} catch (Exception e) {
				return String.valueOf(seconds);
			}
		}
		boolean negative = seconds < 0;
		long abs = Math.abs(seconds);
		long hours = abs / 3600;
		long minutes = (abs % 3600) / 60;
		long secs = abs % 60;
		String text = hours > 0
			? String.format("%d:%02d:%02d", hours, minutes, secs)
			: String.format("%02d:%02d", minutes, secs);
		return negative ? "-" + text : text;
	}

	private void refreshText() {
		setText(formatElapsedTime());
	}

	private void updateTicker() {
		tickerHandler.removeCallbacks(tickRunnable);
		if (running && isVisibleForTicking())
			tickerHandler.post(tickRunnable);
	}

	@Override
	protected void onVisibilityChanged(View changedView, int visibility) {
		super.onVisibilityChanged(changedView, visibility);
		updateTicker();
	}

	@Override
	protected void onWindowVisibilityChanged(int visibility) {
		super.onWindowVisibilityChanged(visibility);
		windowVisible = visibility == VISIBLE;
		updateTicker();
	}

	// ATL View declares no detach hook; kept for parity.
	protected void onDetachedFromWindow() {
		tickerHandler.removeCallbacks(tickRunnable);
	}
}
