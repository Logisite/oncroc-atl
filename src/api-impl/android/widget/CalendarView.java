package android.widget;

import android.content.Context;
import android.content.res.TypedArray;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.format.DateFormatSymbols;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import com.android.internal.R;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/* Month grid calendar. Rendering is a weekday header plus
 * week rows of day cells rebuilt whenever the shown month,
 * selection, or configuration changes; prev/next header
 * buttons move months (AOSP swipes, buttons are the
 * desktop-visible equivalent). Dates are normalized to
 * start-of-day in the default time zone. min/max dates
 * clamp selection and grey out-of-range days. */
public class CalendarView extends FrameLayout {

	public interface OnDateChangeListener {
		void onSelectedDayChange(CalendarView view, int year, int month, int dayOfMonth);
	}

	private final LinearLayout root;
	private final TextView monthTitle;
	private final LinearLayout weekHeader;
	private final LinearLayout weeksBox;

	private long selectedDate;
	private long minDate;
	private long maxDate;
	private int firstDayOfWeek;
	private int shownWeekCount = 6;
	private boolean showWeekNumber = true;
	private int dateTextAppearance;
	private int weekDayTextAppearance;
	private int focusedMonthDateColor = Color.BLACK;
	private int unfocusedMonthDateColor = 0xFF888888;
	private int weekNumberColor = 0xFF888888;
	private int weekSeparatorLineColor = 0xFF888888;
	private int selectedWeekBackgroundColor;
	private Drawable selectedDateVerticalBar;
	private OnDateChangeListener dateChangeListener;

	public CalendarView(Context context) {
		this(context, null, 0, 0);
	}

	public CalendarView(Context context, AttributeSet attributeSet) {
		this(context, attributeSet, 0, 0);
	}

	public CalendarView(Context context, AttributeSet attributeSet, int defStyleAttr) {
		this(context, attributeSet, defStyleAttr, 0);
	}

	public CalendarView(Context context, AttributeSet attributeSet, int defStyleAttr, int defStyleRes) {
		super(context, attributeSet, defStyleAttr, defStyleRes);

		Calendar now = Calendar.getInstance();
		selectedDate = startOfDay(now.get(Calendar.YEAR), now.get(Calendar.MONTH),
			now.get(Calendar.DAY_OF_MONTH));
		minDate = startOfDay(1900, Calendar.JANUARY, 1);
		maxDate = startOfDay(2100, Calendar.DECEMBER, 31);
		firstDayOfWeek = now.getFirstDayOfWeek();

		TypedArray a = context.obtainStyledAttributes(
		    attributeSet, R.styleable.CalendarView, defStyleAttr, defStyleRes);
		firstDayOfWeek = a.getInt(R.styleable.CalendarView_firstDayOfWeek, firstDayOfWeek);
		shownWeekCount = a.getInt(R.styleable.CalendarView_shownWeekCount, shownWeekCount);
		showWeekNumber = a.getBoolean(R.styleable.CalendarView_showWeekNumber, showWeekNumber);
		dateTextAppearance = a.getResourceId(R.styleable.CalendarView_dateTextAppearance, 0);
		weekDayTextAppearance = a.getResourceId(R.styleable.CalendarView_weekDayTextAppearance, 0);
		focusedMonthDateColor = a.getColor(R.styleable.CalendarView_focusedMonthDateColor, focusedMonthDateColor);
		unfocusedMonthDateColor = a.getColor(R.styleable.CalendarView_unfocusedMonthDateColor, unfocusedMonthDateColor);
		weekNumberColor = a.getColor(R.styleable.CalendarView_weekNumberColor, weekNumberColor);
		weekSeparatorLineColor = a.getColor(R.styleable.CalendarView_weekSeparatorLineColor, weekSeparatorLineColor);
		selectedWeekBackgroundColor = a.getColor(
			R.styleable.CalendarView_selectedWeekBackgroundColor, selectedWeekBackgroundColor);
		selectedDateVerticalBar = a.getDrawable(R.styleable.CalendarView_selectedDateVerticalBar);
		a.recycle();
		// minDate/maxDate attributes are epoch-millis integers
		// that do not survive ATL's dimension-typed styleable
		// reads; the defaults above stand until setMinDate /
		// setMaxDate are called programmatically.

		root = new LinearLayout(context);
		root.setOrientation(LinearLayout.VERTICAL);

		LinearLayout headerRow = new LinearLayout(context);
		headerRow.setGravity(Gravity.CENTER_VERTICAL);
		TextView prevButton = new TextView(context);
		prevButton.setText("<");
		prevButton.setGravity(Gravity.CENTER);
		prevButton.setOnClickListener(new OnClickListener() {
			public void onClick(View view) {
				moveMonth(-1);
			}
		});
		headerRow.addView(prevButton, new LinearLayout.LayoutParams(
			LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

		monthTitle = new TextView(context);
		monthTitle.setGravity(Gravity.CENTER);
		headerRow.addView(monthTitle, new LinearLayout.LayoutParams(
			0, LayoutParams.WRAP_CONTENT, 1.0f));

		TextView nextButton = new TextView(context);
		nextButton.setText(">");
		nextButton.setGravity(Gravity.CENTER);
		nextButton.setOnClickListener(new OnClickListener() {
			public void onClick(View view) {
				moveMonth(1);
			}
		});
		headerRow.addView(nextButton, new LinearLayout.LayoutParams(
			LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
		root.addView(headerRow, new LinearLayout.LayoutParams(
			LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

		weekHeader = new LinearLayout(context);
		root.addView(weekHeader, new LinearLayout.LayoutParams(
			LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

		weeksBox = new LinearLayout(context);
		weeksBox.setOrientation(LinearLayout.VERTICAL);
		root.addView(weeksBox, new LinearLayout.LayoutParams(
			LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

		addView(root, new FrameLayout.LayoutParams(
			LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

		rebuild();
	}

	private static long startOfDay(int year, int month, int day) {
		Calendar cal = Calendar.getInstance();
		cal.clear();
		cal.set(year, month, day);
		return cal.getTimeInMillis();
	}

	private Calendar calendarOf(long millis) {
		Calendar cal = Calendar.getInstance();
		cal.setTimeInMillis(millis);
		return cal;
	}

	private void moveMonth(int deltaMonths) {
		Calendar cal = calendarOf(selectedDate);
		cal.add(Calendar.MONTH, deltaMonths);
		long target = startOfDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH),
			Math.min(cal.get(Calendar.DAY_OF_MONTH),
				cal.getActualMaximum(Calendar.DAY_OF_MONTH)));
		setDate(target, true, false);
	}

	private void rebuild() {
		Calendar selected = calendarOf(selectedDate);
		int year = selected.get(Calendar.YEAR);
		int month = selected.get(Calendar.MONTH);
		monthTitle.setText(new SimpleDateFormat("MMMM yyyy", Locale.getDefault())
			.format(selected.getTime()));

		String[] weekdayNames = new DateFormatSymbols(Locale.getDefault()).getShortWeekdays();
		weekHeader.removeAllViews();
		if (showWeekNumber) {
			TextView spacer = new TextView(getContext());
			weekHeader.addView(spacer, dayCellParams(0.5f));
		}
		for (int i = 0; i < 7; i++) {
			int dayIndex = ((firstDayOfWeek - 1 + i) % 7) + 1;
			TextView header = new TextView(getContext());
			header.setText(weekdayNames[dayIndex]);
			header.setGravity(Gravity.CENTER);
			if (weekDayTextAppearance != 0)
				header.setTextAppearance(weekDayTextAppearance);
			weekHeader.addView(header, dayCellParams(1.0f));
		}

		weeksBox.removeAllViews();
		Calendar cursor = Calendar.getInstance();
		cursor.clear();
		cursor.set(year, month, 1);
		int offset = (cursor.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7;
		cursor.add(Calendar.DAY_OF_MONTH, -offset);

		for (int week = 0; week < shownWeekCount; week++) {
			LinearLayout row = new LinearLayout(getContext());
			if (showWeekNumber) {
				TextView number = new TextView(getContext());
				number.setText(String.valueOf(cursor.get(Calendar.WEEK_OF_YEAR)));
				number.setTextColor(weekNumberColor);
				number.setGravity(Gravity.CENTER);
				row.addView(number, dayCellParams(0.5f));
			}
			for (int dow = 0; dow < 7; dow++) {
				final long cellMillis = startOfDay(cursor.get(Calendar.YEAR),
					cursor.get(Calendar.MONTH), cursor.get(Calendar.DAY_OF_MONTH));
				final boolean inMonth = cursor.get(Calendar.MONTH) == month;
				final boolean enabled = cellMillis >= startOfDay(
						calendarOf(minDate).get(Calendar.YEAR),
						calendarOf(minDate).get(Calendar.MONTH),
						calendarOf(minDate).get(Calendar.DAY_OF_MONTH))
					&& cellMillis <= startOfDay(
						calendarOf(maxDate).get(Calendar.YEAR),
						calendarOf(maxDate).get(Calendar.MONTH),
						calendarOf(maxDate).get(Calendar.DAY_OF_MONTH));
				TextView cell = new TextView(getContext());
				cell.setText(String.valueOf(cursor.get(Calendar.DAY_OF_MONTH)));
				cell.setGravity(Gravity.CENTER);
				if (dateTextAppearance != 0)
					cell.setTextAppearance(dateTextAppearance);
				boolean isSelected = cellMillis == selectedDate;
				if (isSelected && selectedDateVerticalBar != null)
					cell.setBackgroundDrawable(selectedDateVerticalBar);
				else if (isSelected && selectedWeekBackgroundColor != 0)
					cell.setBackgroundColor(selectedWeekBackgroundColor);
				if (isSelected)
					cell.setTypeface(Typeface.DEFAULT_BOLD);
				cell.setTextColor(inMonth && enabled
					? focusedMonthDateColor : unfocusedMonthDateColor);
				cell.setEnabled(enabled);
				if (enabled) {
					cell.setOnClickListener(new OnClickListener() {
						public void onClick(View view) {
							setDate(cellMillis, true, false);
						}
					});
				}
				row.addView(cell, dayCellParams(1.0f));
				cursor.add(Calendar.DAY_OF_MONTH, 1);
			}
			weeksBox.addView(row, new LinearLayout.LayoutParams(
				LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
		}
	}

	private LinearLayout.LayoutParams dayCellParams(float weight) {
		return new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, weight);
	}

	@Override
	public CharSequence getAccessibilityClassName() {
		return CalendarView.class.getName();
	}

	public long getDate() {
		return selectedDate;
	}

	public void setDate(long date) {
		setDate(date, true, true);
	}

	public void setDate(long date, boolean notify, boolean animate) {
		Calendar cal = calendarOf(date);
		long day = startOfDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH),
			cal.get(Calendar.DAY_OF_MONTH));
		Calendar minCal = calendarOf(minDate);
		long minDay = startOfDay(minCal.get(Calendar.YEAR), minCal.get(Calendar.MONTH),
			minCal.get(Calendar.DAY_OF_MONTH));
		Calendar maxCal = calendarOf(maxDate);
		long maxDay = startOfDay(maxCal.get(Calendar.YEAR), maxCal.get(Calendar.MONTH),
			maxCal.get(Calendar.DAY_OF_MONTH));
		if (day < minDay)
			day = minDay;
		if (day > maxDay)
			day = maxDay;
		if (day == selectedDate)
			return;
		selectedDate = day;
		rebuild();
		if (notify && dateChangeListener != null) {
			Calendar chosen = calendarOf(selectedDate);
			dateChangeListener.onSelectedDayChange(this,
				chosen.get(Calendar.YEAR), chosen.get(Calendar.MONTH),
				chosen.get(Calendar.DAY_OF_MONTH));
		}
	}

	public void setOnDateChangeListener(OnDateChangeListener listener) {
		dateChangeListener = listener;
	}

	public long getMinDate() {
		return minDate;
	}

	public void setMinDate(long minDate) {
		this.minDate = minDate;
		if (selectedDate < minDate)
			setDate(minDate, false, false);
		rebuild();
	}

	public long getMaxDate() {
		return maxDate;
	}

	public void setMaxDate(long maxDate) {
		this.maxDate = maxDate;
		if (selectedDate > maxDate)
			setDate(maxDate, false, false);
		rebuild();
	}

	public int getFirstDayOfWeek() {
		return firstDayOfWeek;
	}

	public void setFirstDayOfWeek(int firstDayOfWeek) {
		this.firstDayOfWeek = firstDayOfWeek;
		rebuild();
	}

	public boolean getShowWeekNumber() {
		return showWeekNumber;
	}

	public void setShowWeekNumber(boolean showWeekNumber) {
		this.showWeekNumber = showWeekNumber;
		rebuild();
	}

	public int getShownWeekCount() {
		return shownWeekCount;
	}

	public void setShownWeekCount(int shownWeekCount) {
		this.shownWeekCount = shownWeekCount;
		rebuild();
	}

	public int getDateTextAppearance() {
		return dateTextAppearance;
	}

	public void setDateTextAppearance(int resId) {
		dateTextAppearance = resId;
		rebuild();
	}

	public int getWeekDayTextAppearance() {
		return weekDayTextAppearance;
	}

	public void setWeekDayTextAppearance(int resId) {
		weekDayTextAppearance = resId;
		rebuild();
	}

	public int getFocusedMonthDateColor() {
		return focusedMonthDateColor;
	}

	public void setFocusedMonthDateColor(int color) {
		focusedMonthDateColor = color;
		rebuild();
	}

	public int getUnfocusedMonthDateColor() {
		return unfocusedMonthDateColor;
	}

	public void setUnfocusedMonthDateColor(int color) {
		unfocusedMonthDateColor = color;
		rebuild();
	}

	public int getWeekNumberColor() {
		return weekNumberColor;
	}

	public void setWeekNumberColor(int color) {
		weekNumberColor = color;
		rebuild();
	}

	public int getWeekSeparatorLineColor() {
		return weekSeparatorLineColor;
	}

	public void setWeekSeparatorLineColor(int color) {
		weekSeparatorLineColor = color;
	}

	public int getSelectedWeekBackgroundColor() {
		return selectedWeekBackgroundColor;
	}

	public void setSelectedWeekBackgroundColor(int color) {
		selectedWeekBackgroundColor = color;
		rebuild();
	}

	public Drawable getSelectedDateVerticalBar() {
		return selectedDateVerticalBar;
	}

	public void setSelectedDateVerticalBar(Drawable drawable) {
		selectedDateVerticalBar = drawable;
		rebuild();
	}

	public void setSelectedDateVerticalBar(int resId) {
		setSelectedDateVerticalBar(resId != 0 ? getContext().getDrawable(resId) : null);
	}

	@Override
	protected void onConfigurationChanged(Configuration newConfig) {
		super.onConfigurationChanged(newConfig);
		rebuild();
	}
}
