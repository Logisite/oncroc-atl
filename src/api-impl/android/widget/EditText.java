package android.widget;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.SpannableStringBuilder;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

public class EditText extends TextView {

	private int inputType = android.text.InputType.TYPE_CLASS_TEXT;

	public EditText(Context context) {
		super(context);
	}

	public EditText(Context context, AttributeSet attrs) {
		super(context, attrs);
	}

	public EditText(Context context, AttributeSet attrs, int defStyle, int defStyleRes) {
		super(context, attrs, defStyle, defStyleRes);
	}

	@Override
	protected native long native_constructor(Context context, AttributeSet attrs);
	protected native String native_getText(long widget);
	protected native void native_setText(long widget, String text);
	protected native void native_setHint(long widget, CharSequence s);
	protected native CharSequence native_getHint(long widget); // gtk_entry_set_placeholder_text
	protected native void native_setSelection(long widget, int start, int stop);
	protected native int native_getSelectionStart(long widget);
	protected native int native_getSelectionEnd(long widget);

	private boolean styleShortcutsEnabled = true;

	@Override
	public boolean onTouchEvent(MotionEvent event) {
		return native_gtkEventPropagation();
	}

	public Editable getText() {
		return new SpannableStringBuilder(native_getText(widget));
	}

	public Editable getEditableText() {
		return new SpannableStringBuilder(native_getText(widget));
	}

	@Override
	public void setInputType(int type) {
		inputType = type;
	}

	@Override
	public int getInputType() {
		return inputType;
	}

	@Override
	public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
		if (outAttrs != null) {
			outAttrs.inputType = inputType;
			outAttrs.packageName = getContext().getPackageName();
			outAttrs.fieldId = getId();
			outAttrs.hintText = native_getHint(widget);
			String text = native_getText(widget);
			outAttrs.setInitialSurroundingText(text);
			outAttrs.initialSelStart = native_getSelectionStart(widget);
			outAttrs.initialSelEnd = native_getSelectionEnd(widget);
			outAttrs.initialCapsMode = getCursorCapsMode(inputType);
			outAttrs.imeOptions = getImeOptions();
		}
		return new EditableInputConnection(this, true);
	}

	private int getCursorCapsMode(int reqModes) {
		String text = native_getText(widget);
		int cursor = native_getSelectionEnd(widget);
		if (text == null || cursor < 0)
			return 0;
		return TextUtils.getCapsMode(text, Math.min(cursor, text.length()), reqModes);
	}

	@Override
	public void setText(CharSequence text) {
		native_setText(widget, text == null ? "" : text.toString());
	}
	@Override
	public void setTextSize(float size) {}

	@Override
	public void setCompoundDrawables(Drawable left, Drawable top, Drawable right, Drawable bottom) {}

	@Override
	public void setHint(CharSequence s) {
		native_setHint(widget, s == null ? "" : s.toString());
	}

	@Override
	public CharSequence getHint() {
		return native_getHint(widget);
	}

	public void selectAll() {
		String text = native_getText(widget);
		setSelection(0, text != null ? text.length() : 0);
	}

	@Override
	public void setEllipsize(TextUtils.TruncateAt truncateAt) {
		super.setEllipsize(truncateAt);
	}

	public void setSelection(int index) {
		setSelection(index, index);
	}

	@Override
	public void setSelection(int start, int stop) {
		String text = native_getText(widget);
		int len = text != null ? text.length() : 0;
		start = Math.max(0, Math.min(start, len));
		stop = Math.max(0, Math.min(stop, len));
		if (start > stop) {
			int tmp = start;
			start = stop;
			stop = tmp;
		}
		super.setSelection(start, stop);
		native_setSelection(widget, start, stop);
	}

	@Override
	public int getSelectionStart() {
		return native_getSelectionStart(widget);
	}

	@Override
	public int getSelectionEnd() {
		return native_getSelectionEnd(widget);
	}

	public void extendSelection(int index) {
		setSelection(getSelectionStart(), index);
	}

	public boolean isStyleShortcutEnabled() {
		return styleShortcutsEnabled;
	}

	public void setStyleShortcutsEnabled(boolean enabled) {
		this.styleShortcutsEnabled = enabled;
	}

	public boolean onKeyShortcut(int keyCode, KeyEvent event) {
		return false;
	}

	public boolean onTextContextMenuItem(int id) {
		return false;
	}

	@Override
	public CharSequence getAccessibilityClassName() {
		return "android.widget.EditText";
	}
}
