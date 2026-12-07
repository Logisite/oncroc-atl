package android.widget;

import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.CompletionInfo;
import android.view.inputmethod.CorrectionInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;

/* InputConnection for ATL's EditText. The native keyboard
 * and IME clients drive the editor through here: every
 * operation reads the live native text, applies the edit,
 * and writes it back with the corrected selection, since
 * ATL's GtkEntry is the source of truth (the Java text
 * field is not reliably synced from native typing).
 * Composing state is tracked as a range; there are no
 * composing spans in the native widget. Lives in
 * android.widget (unlike AOSP's internal package) so it
 * can reach EditText's protected natives. */
public class EditableInputConnection extends BaseInputConnection {

	private final View targetView;
	private int composingStart = -1;
	private int composingEnd = -1;
	private boolean batching;

	public EditableInputConnection(View targetView, boolean fullEditor) {
		super(targetView, fullEditor);
		this.targetView = targetView;
	}

	private EditText editText() {
		return targetView instanceof EditText ? (EditText) targetView : null;
	}

	private String currentText() {
		EditText editor = editText();
		if (editor == null)
			return "";
		String text = editor.native_getText(editor.widget);
		return text != null ? text : "";
	}

	private void applyText(String newText, int cursor) {
		EditText editor = editText();
		if (editor == null)
			return;
		editor.native_setText(editor.widget, newText);
		editor.setSelection(cursor, cursor);
	}

	private int cursorAfterInsert(int insertStart, int insertedLength, int newCursorPosition) {
		if (newCursorPosition > 0)
			return insertStart + insertedLength + newCursorPosition - 1;
		return insertStart + newCursorPosition;
	}

	private boolean replaceRange(int start, int end, CharSequence text, int newCursorPosition) {
		EditText editor = editText();
		if (editor == null)
			return false;
		String current = currentText();
		start = Math.max(0, Math.min(start, current.length()));
		end = Math.max(start, Math.min(end, current.length()));
		String replacement = text != null ? text.toString() : "";
		String updated = current.substring(0, start) + replacement + current.substring(end);
		int cursor = cursorAfterInsert(start, replacement.length(), newCursorPosition);
		cursor = Math.max(0, Math.min(cursor, updated.length()));
		applyText(updated, cursor);
		return true;
	}

	private int[] activeRange() {
		EditText editor = editText();
		if (editor == null)
			return new int[] {0, 0};
		if (composingStart >= 0)
			return new int[] {composingStart, composingEnd};
		int start = editor.getSelectionStart();
		int end = editor.getSelectionEnd();
		if (start < 0)
			start = 0;
		if (end < start)
			end = start;
		return new int[] {start, end};
	}

	@Override
	public Editable getEditable() {
		// Snapshot semantics: ATL has no live Java Editable
		// behind the native entry; mutations must go through
		// the InputConnection methods below.
		return new SpannableStringBuilder(currentText());
	}

	@Override
	public boolean beginBatchEdit() {
		batching = true;
		return true;
	}

	@Override
	public boolean endBatchEdit() {
		batching = false;
		return true;
	}

	@Override
	public boolean clearMetaKeyStates(int states) {
		return false;
	}

	@Override
	public boolean commitText(CharSequence text, int newCursorPosition) {
		int[] range = activeRange();
		boolean result = replaceRange(range[0], range[1], text, newCursorPosition);
		composingStart = composingEnd = -1;
		return result;
	}

	@Override
	public boolean setComposingText(CharSequence text, int newCursorPosition) {
		int[] range = activeRange();
		boolean result = replaceRange(range[0], range[1], text, newCursorPosition);
		int length = text != null ? text.length() : 0;
		composingStart = range[0];
		composingEnd = range[0] + Math.min(length, currentText().length() - range[0]);
		return result;
	}

	@Override
	public boolean setComposingRegion(int start, int end) {
		String current = currentText();
		composingStart = Math.max(0, Math.min(start, current.length()));
		composingEnd = Math.max(composingStart, Math.min(end, current.length()));
		return true;
	}

	@Override
	public boolean finishComposingText() {
		composingStart = composingEnd = -1;
		return true;
	}

	@Override
	public boolean deleteSurroundingText(int beforeLength, int afterLength) {
		EditText editor = editText();
		if (editor == null)
			return false;
		if (beforeLength < 0 || afterLength < 0)
			return false;
		String current = currentText();
		int selStart = Math.max(0, editor.getSelectionStart());
		int selEnd = Math.max(selStart, editor.getSelectionEnd());
		int from = Math.max(0, selStart - beforeLength);
		int to = Math.min(current.length(), selEnd + afterLength);
		String updated = current.substring(0, from) + current.substring(to);
		applyText(updated, from);
		composingStart = composingEnd = -1;
		return true;
	}

	@Override
	public boolean setSelection(int start, int end) {
		EditText editor = editText();
		if (editor == null)
			return false;
		editor.setSelection(start, end);
		return true;
	}

	@Override
	public CharSequence getTextBeforeCursor(int length, int flags) {
		EditText editor = editText();
		if (editor == null)
			return null;
		String current = currentText();
		int cursor = Math.max(0, Math.min(editor.getSelectionStart(), current.length()));
		int from = Math.max(0, cursor - Math.max(0, length));
		return current.substring(from, cursor);
	}

	@Override
	public CharSequence getTextAfterCursor(int length, int flags) {
		EditText editor = editText();
		if (editor == null)
			return null;
		String current = currentText();
		int cursor = Math.max(0, Math.min(editor.getSelectionEnd(), current.length()));
		int to = Math.min(current.length(), cursor + Math.max(0, length));
		return current.substring(cursor, to);
	}

	@Override
	public CharSequence getSelectedText(int flags) {
		EditText editor = editText();
		if (editor == null)
			return null;
		String current = currentText();
		int start = Math.max(0, Math.min(editor.getSelectionStart(), current.length()));
		int end = Math.max(start, Math.min(editor.getSelectionEnd(), current.length()));
		return end > start ? current.substring(start, end) : null;
	}

	@Override
	public int getCursorCapsMode(int reqModes) {
		EditText editor = editText();
		if (editor == null)
			return 0;
		String current = currentText();
		int cursor = Math.max(0, Math.min(editor.getSelectionEnd(), current.length()));
		return TextUtils.getCapsMode(current, cursor, reqModes);
	}

	@Override
	public ExtractedText getExtractedText(ExtractedTextRequest request, int flags) {
		EditText editor = editText();
		if (editor == null)
			return null;
		ExtractedText extracted = new ExtractedText();
		extracted.text = currentText();
		extracted.startOffset = 0;
		extracted.selectionStart = Math.max(0, editor.getSelectionStart());
		extracted.selectionEnd = Math.max(extracted.selectionStart, editor.getSelectionEnd());
		extracted.partialStartOffset = composingStart;
		extracted.partialEndOffset = composingEnd;
		extracted.flags = 0;
		if (extracted.selectionStart != extracted.selectionEnd)
			extracted.flags |= ExtractedText.FLAG_SELECTING;
		if ((editor.getInputType() & android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) == 0)
			extracted.flags |= ExtractedText.FLAG_SINGLE_LINE;
		try {
			extracted.hint = editor.native_getHint(editor.widget);
		} catch (Exception e) {
			extracted.hint = null;
		}
		return extracted;
	}

	@Override
	public boolean commitCompletion(CompletionInfo completion) {
		if (completion == null || completion.getText() == null)
			return false;
		return commitText(completion.getText(), 1);
	}

	@Override
	public boolean commitCorrection(CorrectionInfo correction) {
		if (correction == null || correction.getNewText() == null)
			return false;
		// Corrections carry their own range in AOSP; ATL has
		// no span support to apply it against, so the corrected
		// text replaces the current selection/composing range.
		return commitText(correction.getNewText(), 1);
	}

	@Override
	public boolean sendKeyEvent(KeyEvent event) {
		return targetView != null && targetView.dispatchKeyEvent(event);
	}

	@Override
	public boolean performEditorAction(int actionCode) {
		if (targetView instanceof TextView) {
			((TextView) targetView).onEditorAction(actionCode);
			return true;
		}
		return false;
	}

	@Override
	public boolean performContextMenuAction(int id) {
		return false;
	}

	@Override
	public boolean performPrivateCommand(String action, Bundle data) {
		return false;
	}

	@Override
	public boolean reportFullscreenMode(boolean enabled) {
		return false;
	}
}
