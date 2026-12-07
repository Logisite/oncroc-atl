package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.os.Handler;
import android.text.InputType;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeProvider;
import android.view.inputmethod.EditorInfo;
import com.android.internal.R;

/* Vertical value wheel, ATL-style: increment/decrement
 * buttons around the entry field instead of a flinging
 * wheel, with the same state machine (min/max/value,
 * wrap-around, displayed values, formatter, listeners)
 * the API promises. Long-press repeats on the buttons at
 * the long-press update interval. Layout-XML NumberPicker
 * attributes (minValue, maxValue, ...) are not in ATL's
 * generated styleables, so configuration is programmatic;
 * internal attrs that do exist (solidColor, divider
 * height) are read. */
public class NumberPicker extends LinearLayout {

	public interface Formatter {
		String format(int value);
	}

	public interface OnScrollListener {
		int SCROLL_STATE_FLING = 2;
		int SCROLL_STATE_IDLE = 0;
		int SCROLL_STATE_TOUCH_SCROLL = 1;

		void onScrollStateChange(NumberPicker view, int scrollState);
	}

	public interface OnValueChangeListener {
		void onValueChange(NumberPicker picker, int oldVal, int newVal);
	}

	private static final long DEFAULT_LONG_PRESS_UPDATE_INTERVAL = 300;

	private final Button decrementButton;
	private final EditText inputText;
	private final Button incrementButton;
	private final Handler longPressHandler = new Handler();

	private int minValue = 0;
	private int maxValue = 100;
	private int value = 0;
	private boolean wrapSelectorWheel;
	private String[] displayedValues;
	private Formatter formatter;
	private OnValueChangeListener valueChangeListener;
	private OnScrollListener scrollListener;
	private int textColor;
	private float textSize;
	private int selectionDividerHeight;
	private int solidColor;
	private long longPressUpdateInterval = DEFAULT_LONG_PRESS_UPDATE_INTERVAL;

	private final Runnable incrementRepeat = new Runnable() {
		public void run() {
			changeValueBy(1);
			longPressHandler.postDelayed(this, longPressUpdateInterval);
		}
	};

	private final Runnable decrementRepeat = new Runnable() {
		public void run() {
			changeValueBy(-1);
			longPressHandler.postDelayed(this, longPressUpdateInterval);
		}
	};

	public NumberPicker(Context context) {
		this(context, null, 0, 0);
	}

	public NumberPicker(Context context, AttributeSet attributeSet) {
		this(context, attributeSet, 0, 0);
	}

	public NumberPicker(Context context, AttributeSet attributeSet, int defStyleAttr) {
		this(context, attributeSet, defStyleAttr, 0);
	}

	public NumberPicker(Context context, AttributeSet attributeSet, int defStyleAttr, int defStyleRes) {
		super(context, attributeSet, defStyleAttr, defStyleRes);
		setOrientation(VERTICAL);
		setGravity(Gravity.CENTER_HORIZONTAL);

		TypedArray a = context.obtainStyledAttributes(
		    attributeSet, R.styleable.NumberPicker, defStyleAttr, defStyleRes);
		solidColor = a.getColor(R.styleable.NumberPicker_solidColor, 0);
		selectionDividerHeight = a.getDimensionPixelSize(
			R.styleable.NumberPicker_selectionDividerHeight, 0);
		a.recycle();

		decrementButton = new Button(context);
		decrementButton.setText("-");
		decrementButton.setOnClickListener(new OnClickListener() {
			public void onClick(View view) {
				changeValueBy(-1);
			}
		});
		decrementButton.setOnTouchListener(new OnTouchListener() {
			public boolean onTouch(View view, MotionEvent event) {
				int action = event.getAction();
				if (action == MotionEvent.ACTION_DOWN) {
					longPressHandler.removeCallbacks(decrementRepeat);
					longPressHandler.postDelayed(decrementRepeat, longPressUpdateInterval);
				} else if (action == MotionEvent.ACTION_UP
				        || action == MotionEvent.ACTION_CANCEL) {
					longPressHandler.removeCallbacks(decrementRepeat);
				}
				return false;
			}
		});
		addView(decrementButton, new LayoutParams(
			LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

		inputText = new EditText(context);
		inputText.setGravity(Gravity.CENTER);
		inputText.setInputType(InputType.TYPE_CLASS_NUMBER);
		inputText.setOnEditorActionListener(new TextView.OnEditorActionListener() {
			public boolean onEditorAction(TextView view, int actionId, KeyEvent event) {
				if (actionId == EditorInfo.IME_ACTION_DONE
				        || actionId == EditorInfo.IME_ACTION_GO
				        || (event != null && event.getAction() == KeyEvent.ACTION_DOWN
				            && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
					commitInput();
					return true;
				}
				return false;
			}
		});
		inputText.setOnFocusChangeListener(new OnFocusChangeListener() {
			public void onFocusChange(View view, boolean hasFocus) {
				if (!hasFocus)
					commitInput();
			}
		});
		addView(inputText, new LayoutParams(
			LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

		incrementButton = new Button(context);
		incrementButton.setText("+");
		incrementButton.setOnClickListener(new OnClickListener() {
			public void onClick(View view) {
				changeValueBy(1);
			}
		});
		incrementButton.setOnTouchListener(new OnTouchListener() {
			public boolean onTouch(View view, MotionEvent event) {
				int action = event.getAction();
				if (action == MotionEvent.ACTION_DOWN) {
					longPressHandler.removeCallbacks(incrementRepeat);
					longPressHandler.postDelayed(incrementRepeat, longPressUpdateInterval);
				} else if (action == MotionEvent.ACTION_UP
				        || action == MotionEvent.ACTION_CANCEL) {
					longPressHandler.removeCallbacks(incrementRepeat);
				}
				return false;
			}
		});
		addView(incrementButton, new LayoutParams(
			LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

		refreshText();
	}

	private void notifyScrollState(int state) {
		if (scrollListener != null)
			scrollListener.onScrollStateChange(this, state);
	}

	private void changeValueBy(int delta) {
		notifyScrollState(OnScrollListener.SCROLL_STATE_TOUCH_SCROLL);
		setValue(value + delta);
		notifyScrollState(OnScrollListener.SCROLL_STATE_IDLE);
	}

	private int clampOrWrap(int newValue) {
		int range = maxValue - minValue;
		if (range < 0)
			return minValue;
		if (wrapSelectorWheel) {
			int span = range + 1;
			int offset = (newValue - minValue) % span;
			if (offset < 0)
				offset += span;
			return minValue + offset;
		}
		return Math.max(minValue, Math.min(newValue, maxValue));
	}

	private String computeValueString(int forValue) {
		if (displayedValues != null) {
			int index = forValue - minValue;
			if (index >= 0 && index < displayedValues.length)
				return displayedValues[index];
		}
		if (formatter != null)
			return formatter.format(forValue);
		return String.valueOf(forValue);
	}

	private void refreshText() {
		String text = computeValueString(value);
		if (!text.equals(inputText.getText().toString())) {
			inputText.setText(text);
			inputText.setSelection(inputText.length());
		}
	}

	private void commitInput() {
		String text = inputText.getText().toString().trim();
		if (displayedValues != null) {
			for (int i = 0; i < displayedValues.length; i++) {
				if (displayedValues[i].equals(text)) {
					setValue(minValue + i);
					return;
				}
			}
			refreshText();
			return;
		}
		try {
			setValue(Integer.parseInt(text));
		} catch (NumberFormatException e) {
			refreshText();
		}
	}

	public int getMinValue() {
		return minValue;
	}

	public void setMinValue(int minValue) {
		if (minValue > maxValue)
			throw new IllegalArgumentException("minValue > maxValue");
		this.minValue = minValue;
		value = clampOrWrap(value);
		refreshText();
	}

	public int getMaxValue() {
		return maxValue;
	}

	public void setMaxValue(int maxValue) {
		if (maxValue < minValue)
			throw new IllegalArgumentException("maxValue < minValue");
		this.maxValue = maxValue;
		value = clampOrWrap(value);
		refreshText();
	}

	public int getValue() {
		return value;
	}

	public void setValue(int value) {
		int newValue = clampOrWrap(value);
		if (newValue == this.value) {
			refreshText();
			return;
		}
		int oldValue = this.value;
		this.value = newValue;
		refreshText();
		if (valueChangeListener != null)
			valueChangeListener.onValueChange(this, oldValue, newValue);
	}

	public boolean getWrapSelectorWheel() {
		return wrapSelectorWheel;
	}

	public void setWrapSelectorWheel(boolean wrapSelectorWheel) {
		this.wrapSelectorWheel = wrapSelectorWheel;
	}

	public String[] getDisplayedValues() {
		return displayedValues;
	}

	public void setDisplayedValues(String[] displayedValues) {
		if (displayedValues != null && displayedValues.length < maxValue - minValue + 1)
			throw new IllegalArgumentException(
				"Displayed values are less than the range of values");
		this.displayedValues = displayedValues;
		refreshText();
	}

	public void setFormatter(Formatter formatter) {
		this.formatter = formatter;
		refreshText();
	}

	public void setOnValueChangedListener(OnValueChangeListener listener) {
		valueChangeListener = listener;
	}

	public void setOnScrollListener(OnScrollListener listener) {
		scrollListener = listener;
	}

	public void setOnLongPressUpdateInterval(long onLongPressUpdateInterval) {
		longPressUpdateInterval = onLongPressUpdateInterval;
	}

	public int getTextColor() {
		return textColor;
	}

	public void setTextColor(int color) {
		textColor = color;
		inputText.setTextColor(color);
	}

	public float getTextSize() {
		return textSize;
	}

	public void setTextSize(float size) {
		textSize = size;
		inputText.setTextSize(size);
	}

	public int getSelectionDividerHeight() {
		return selectionDividerHeight;
	}

	public void setSelectionDividerHeight(int selectionDividerHeight) {
		this.selectionDividerHeight = selectionDividerHeight;
	}

	public int getSolidColor() {
		return solidColor;
	}

	@Override
	public void setEnabled(boolean enabled) {
		super.setEnabled(enabled);
		decrementButton.setEnabled(enabled);
		inputText.setEnabled(enabled);
		incrementButton.setEnabled(enabled);
	}

	/* Wheel scrolling has no fling surface here; a scroll
	 * step moves one value in the drag direction. */
	@Override
	public void scrollBy(int x, int y) {
		if (y == 0)
			return;
		notifyScrollState(OnScrollListener.SCROLL_STATE_FLING);
		setValue(value + (y < 0 ? 1 : -1));
		notifyScrollState(OnScrollListener.SCROLL_STATE_IDLE);
	}

	@Override
	protected int computeVerticalScrollRange() {
		return Math.max(0, maxValue - minValue + 1);
	}

	@Override
	protected int computeVerticalScrollOffset() {
		return Math.max(0, value - minValue);
	}

	@Override
	protected int computeVerticalScrollExtent() {
		return 1;
	}

	// No fading edges in the native rendering.
	protected float getTopFadingEdgeStrength() {
		return 0.0f;
	}

	protected float getBottomFadingEdgeStrength() {
		return 0.0f;
	}

	@Override
	public AccessibilityNodeProvider getAccessibilityNodeProvider() {
		return null;
	}

	/* Input, measure and draw delegation: buttons and the
	 * field handle their own events natively. */
	@Override
	public boolean dispatchTouchEvent(MotionEvent event) {
		return super.dispatchTouchEvent(event);
	}

	@Override
	public boolean dispatchKeyEvent(KeyEvent event) {
		return super.dispatchKeyEvent(event);
	}

	@Override
	public boolean dispatchTrackballEvent(MotionEvent event) {
		return super.dispatchTrackballEvent(event);
	}

	@Override
	protected boolean dispatchHoverEvent(MotionEvent event) {
		return super.dispatchHoverEvent(event);
	}

	@Override
	public boolean onInterceptTouchEvent(MotionEvent event) {
		return super.onInterceptTouchEvent(event);
	}

	@Override
	public boolean onTouchEvent(MotionEvent event) {
		return super.onTouchEvent(event);
	}

	@Override
	public boolean performClick() {
		return super.performClick();
	}

	@Override
	public boolean performLongClick() {
		return super.performLongClick();
	}

	@Override
	public void computeScroll() {
		super.computeScroll();
	}

	@Override
	protected void drawableStateChanged() {
		super.drawableStateChanged();
	}

	@Override
	public void jumpDrawablesToCurrentState() {
		super.jumpDrawablesToCurrentState();
	}

	@Override
	public void onDraw(android.graphics.Canvas canvas) {
		super.onDraw(canvas);
	}

	@Override
	protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
		super.onLayout(changed, left, top, right, bottom);
	}

	@Override
	protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
		super.onMeasure(widthMeasureSpec, heightMeasureSpec);
	}

	// ATL View declares no attach hook; kept for parity.
	protected void onDetachedFromWindow() {
	}
}
