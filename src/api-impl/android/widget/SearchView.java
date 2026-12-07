package android.widget;

import android.app.SearchableInfo;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.os.Parcelable;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.CollapsibleActionView;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import com.android.internal.R;

/* Search field: a text entry with iconified collapse, a
 * close button, an optional submit button, and suggestion
 * plumbing. ATL renders it as a horizontal LinearLayout:
 * search icon (while iconified), the query AutoCompleteTextView,
 * and close/submit ImageViews whose visibility follows the
 * query text. Suggestions come from the app's CursorAdapter
 * on the inner text view; suggestion selection has no hook
 * there, so only clicks are reported. Query refinement
 * appends the AOSP " ?" marker on submit. Saved-state waits
 * on a real AbsSavedState (still an empty stub). */
public class SearchView extends LinearLayout implements CollapsibleActionView {

	public interface OnQueryTextListener {
		boolean onQueryTextChange(String newText);

		boolean onQueryTextSubmit(String query);
	}

	public interface OnCloseListener {
		boolean onClose();
	}

	public interface OnSuggestionsListener {
		boolean onSuggestionClick(int position);

		boolean onSuggestionSelected(int position);
	}

	private final AutoCompleteTextView srcText;
	private final ImageView searchIcon;
	private final ImageView closeButton;
	private final ImageView submitButton;

	private OnQueryTextListener queryListener;
	private OnCloseListener closeListener;
	private OnSuggestionsListener suggestionListener;
	private OnClickListener searchClickListener;
	private OnFocusChangeListener queryFocusListener;

	private boolean iconifiedByDefault = true;
	private boolean iconified = true;
	private boolean submitButtonEnabled;
	private boolean queryRefinementEnabled;
	private int maxWidth = -1;
	private int imeOptions;
	private int inputType;
	private SearchableInfo searchableInfo;
	private CursorAdapter suggestionsAdapter;

	public SearchView(Context context) {
		this(context, null, 0, 0);
	}

	public SearchView(Context context, AttributeSet attributeSet) {
		this(context, attributeSet, 0, 0);
	}

	public SearchView(Context context, AttributeSet attributeSet, int defStyleAttr) {
		this(context, attributeSet, defStyleAttr, 0);
	}

	public SearchView(Context context, AttributeSet attributeSet, int defStyleAttr, int defStyleRes) {
		super(context, attributeSet, defStyleAttr, defStyleRes);
		setOrientation(HORIZONTAL);

		TypedArray a = context.obtainStyledAttributes(
		    attributeSet, R.styleable.SearchView, defStyleAttr, defStyleRes);
		iconifiedByDefault = a.getBoolean(R.styleable.SearchView_iconifiedByDefault, true);
		CharSequence hint = a.getString(R.styleable.SearchView_queryHint);
		imeOptions = a.getInt(R.styleable.SearchView_imeOptions, 0);
		inputType = a.getInt(R.styleable.SearchView_inputType, 0);
		maxWidth = a.getDimensionPixelSize(R.styleable.SearchView_maxWidth, -1);
		a.recycle();
		iconified = iconifiedByDefault;

		searchIcon = new ImageView(context);
		searchIcon.setImageResource(android.R.drawable.ic_menu_search);
		searchIcon.setOnClickListener(new OnClickListener() {
			public void onClick(View view) {
				setIconified(false);
			}
		});
		addView(searchIcon, new LayoutParams(
			LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

		srcText = new AutoCompleteTextView(context);
		srcText.setSingleLine(true);
		if (hint != null)
			srcText.setHint(hint);
		srcText.addTextChangedListener(new TextWatcher() {
			public void beforeTextChanged(CharSequence s, int start, int count, int after) {
			}

			public void onTextChanged(CharSequence s, int start, int before, int count) {
			}

			public void afterTextChanged(Editable s) {
				updateButtonVisibility();
				if (queryListener != null)
					queryListener.onQueryTextChange(s.toString());
			}
		});
		srcText.setOnEditorActionListener(new TextView.OnEditorActionListener() {
			public boolean onEditorAction(TextView view, int actionId, KeyEvent event) {
				if (actionId == EditorInfo.IME_ACTION_SEARCH
				        || actionId == EditorInfo.IME_ACTION_DONE
				        || actionId == EditorInfo.IME_ACTION_GO
				        || (event != null && event.getAction() == KeyEvent.ACTION_DOWN
				            && event.getKeyCode() == KeyEvent.KEYCODE_ENTER))
					return dispatchSubmit();
				return false;
			}
		});
		srcText.setOnItemClickListener(new AdapterView.OnItemClickListener() {
			public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
				if (suggestionListener != null)
					suggestionListener.onSuggestionClick(position);
			}
		});
		addView(srcText, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.0f));

		closeButton = new ImageView(context);
		closeButton.setImageResource(android.R.drawable.ic_menu_close_clear_cancel);
		closeButton.setOnClickListener(new OnClickListener() {
			public void onClick(View view) {
				setQuery("", false);
				if (iconifiedByDefault
				        && (closeListener == null || !closeListener.onClose()))
					setIconified(true);
			}
		});
		addView(closeButton, new LayoutParams(
			LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

		submitButton = new ImageView(context);
		submitButton.setImageResource(android.R.drawable.ic_menu_search);
		submitButton.setOnClickListener(new OnClickListener() {
			public void onClick(View view) {
				dispatchSubmit();
			}
		});
		addView(submitButton, new LayoutParams(
			LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

		applyIconifiedState();
		updateButtonVisibility();
	}

	private void applyIconifiedState() {
		searchIcon.setVisibility(iconified ? VISIBLE : GONE);
		srcText.setVisibility(iconified ? GONE : VISIBLE);
		if (iconified) {
			closeButton.setVisibility(GONE);
			submitButton.setVisibility(GONE);
		} else {
			updateButtonVisibility();
		}
	}

	private void updateButtonVisibility() {
		if (iconified)
			return;
		boolean hasText = srcText.length() > 0;
		closeButton.setVisibility(hasText ? VISIBLE : GONE);
		submitButton.setVisibility(submitButtonEnabled && hasText ? VISIBLE : GONE);
	}

	private boolean dispatchSubmit() {
		if (queryListener == null)
			return false;
		String query = getQuery().toString();
		if (queryRefinementEnabled)
			query = query + " ?";
		return queryListener.onQueryTextSubmit(query);
	}

	@Override
	public CharSequence getAccessibilityClassName() {
		return SearchView.class.getName();
	}

	public CharSequence getQuery() {
		return srcText.getText();
	}

	public void setQuery(CharSequence query, boolean submitButton) {
		srcText.setText(query != null ? query : "");
		srcText.setSelection(srcText.length());
		updateButtonVisibility();
		if (submitButton)
			dispatchSubmit();
	}

	public CharSequence getQueryHint() {
		return srcText.getHint();
	}

	public void setQueryHint(CharSequence hint) {
		srcText.setHint(hint);
	}

	public void setOnQueryTextListener(OnQueryTextListener listener) {
		queryListener = listener;
	}

	public void setOnCloseListener(OnCloseListener listener) {
		closeListener = listener;
	}

	public void setOnSuggestionListener(OnSuggestionsListener listener) {
		suggestionListener = listener;
	}

	public void setSuggestionsAdapter(CursorAdapter adapter) {
		suggestionsAdapter = adapter;
		srcText.setAdapter(adapter);
	}

	public CursorAdapter getSuggestionsAdapter() {
		return suggestionsAdapter;
	}

	public void setSearchableInfo(SearchableInfo searchableInfo) {
		this.searchableInfo = searchableInfo;
	}

	public void setOnQueryTextFocusChangeListener(OnFocusChangeListener listener) {
		queryFocusListener = listener;
		srcText.setOnFocusChangeListener(new OnFocusChangeListener() {
			public void onFocusChange(View view, boolean hasFocus) {
				if (queryFocusListener != null)
					queryFocusListener.onFocusChange(view, hasFocus);
			}
		});
	}

	public void setOnSearchClickListener(OnClickListener listener) {
		searchClickListener = listener;
	}

	public boolean isIconified() {
		return iconified;
	}

	public boolean isIconifiedByDefault() {
		return iconifiedByDefault;
	}

	/** @deprecated Alias kept for the SDK signature. */
	public boolean isIconfiedByDefault() {
		return iconifiedByDefault;
	}

	public void setIconifiedByDefault(boolean iconifiedByDefault) {
		this.iconifiedByDefault = iconifiedByDefault;
	}

	public void setIconified(boolean iconified) {
		if (this.iconified == iconified)
			return;
		this.iconified = iconified;
		applyIconifiedState();
		if (!iconified) {
			srcText.requestFocus();
			if (searchClickListener != null)
				searchClickListener.onClick(this);
		}
	}

	@Override
	public void onActionViewCollapsed() {
		setIconified(true);
		if (closeListener != null)
			closeListener.onClose();
	}

	@Override
	public void onActionViewExpanded() {
		setIconified(false);
	}

	public boolean isSubmitButtonEnabled() {
		return submitButtonEnabled;
	}

	public void setSubmitButtonEnabled(boolean submitButtonEnabled) {
		this.submitButtonEnabled = submitButtonEnabled;
		updateButtonVisibility();
	}

	public boolean isQueryRefinementEnabled() {
		return queryRefinementEnabled;
	}

	public void setQueryRefinementEnabled(boolean queryRefinementEnabled) {
		this.queryRefinementEnabled = queryRefinementEnabled;
	}

	public int getMaxWidth() {
		return maxWidth;
	}

	public void setMaxWidth(int maxWidth) {
		this.maxWidth = maxWidth;
		requestLayout();
	}

	public int getImeOptions() {
		return imeOptions;
	}

	public void setImeOptions(int imeOptions) {
		this.imeOptions = imeOptions;
		srcText.setImeOptions(imeOptions);
	}

	public int getInputType() {
		return inputType;
	}

	public void setInputType(int inputType) {
		this.inputType = inputType;
		srcText.setInputType(inputType);
	}

	@Override
	public void clearFocus() {
		super.clearFocus();
		srcText.clearFocus();
	}

	@Override
	public boolean requestFocus(int direction, Rect previouslyFocusedRect) {
		if (!iconified)
			return srcText.requestFocus(direction, previouslyFocusedRect);
		return super.requestFocus(direction, previouslyFocusedRect);
	}

	@Override
	public void onWindowFocusChanged(boolean hasWindowFocus) {
		super.onWindowFocusChanged(hasWindowFocus);
	}

	@Override
	public boolean onKeyDown(int keyCode, KeyEvent event) {
		if (keyCode == KeyEvent.KEYCODE_ESCAPE && !iconified) {
			setIconified(true);
			return true;
		}
		if (keyCode == KeyEvent.KEYCODE_SEARCH && iconified) {
			setIconified(false);
			return true;
		}
		return super.onKeyDown(keyCode, event);
	}

	@Override
	protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
		super.onMeasure(widthMeasureSpec, heightMeasureSpec);
		if (maxWidth > 0 && getMeasuredWidth() > maxWidth)
			setMeasuredDimension(maxWidth, getMeasuredHeight());
	}

	@Override
	protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
		super.onLayout(changed, left, top, right, bottom);
	}

	// ATL View declares no attach hooks; kept for parity.
	protected void onDetachedFromWindow() {
	}

	// Hierarchy state saving is not implemented in ATL yet
	// (AbsSavedState is an empty stub); parity only.
	protected Parcelable onSaveInstanceState() {
		return null;
	}

	protected void onRestoreInstanceState(Parcelable state) {
	}
}
