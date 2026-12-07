/*
 * Copyright (C) 2007-2008 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */
package android.view.inputmethod;
import android.atl.annotation.Export;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.view.KeyEvent;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * The InputConnection interface is the communication channel from an
 * {@link InputMethod} back to the application that is receiving its input. It
 * is used to perform such things as reading text around the cursor,
 * committing text to the text box, and sending raw key events to the application.
 *
 * <p>Applications should never directly implement this interface, but instead
 * subclass from {@link BaseInputConnection}.  This will ensure that the
 * application does not break when new methods are added to the interface.
 */
public interface InputConnection {
	/**
	 * Flag for use with {@link #getTextAfterCursor} and
	 * {@link #getTextBeforeCursor} to have style information returned along
	 * with the text.  If not set, you will receive only the raw text.  If
	 * set, you may receive a complex CharSequence of both text and style
	 * spans.
	 */
	static final int GET_TEXT_WITH_STYLES = 0x0001;

	/**
	 * Flag for use with {@link #getExtractedText} to indicate you would
	 * like to receive updates when the extracted text changes.
	 */
	public static final int GET_EXTRACTED_TEXT_MONITOR = 0x0001;

	/** Cursor update request: report changes immediately. */
	public static final int CURSOR_UPDATE_IMMEDIATE = 1;
	/** Cursor update request: monitor cursor continuously. */
	public static final int CURSOR_UPDATE_MONITOR = 2;
	/** Cursor update filter: editor bounds. */
	public static final int CURSOR_UPDATE_FILTER_EDITOR_BOUNDS = 4;
	/** Cursor update filter: character bounds. */
	public static final int CURSOR_UPDATE_FILTER_CHARACTER_BOUNDS = 8;
	/** Cursor update filter: insertion marker. */
	public static final int CURSOR_UPDATE_FILTER_INSERTION_MARKER = 16;
	/** Cursor update filter: visible line bounds. */
	public static final int CURSOR_UPDATE_FILTER_VISIBLE_LINE_BOUNDS = 32;
	/** Cursor update filter: text appearance. */
	public static final int CURSOR_UPDATE_FILTER_TEXT_APPEARANCE = 64;

	/** InputContentInfo flag: grant read permission for the content URI. */
	public static final int INPUT_CONTENT_GRANT_READ_URI_PERMISSION = 1;

	/** Handwriting gesture result: no result yet / unknown. */
	public static final int HANDWRITING_GESTURE_RESULT_UNKNOWN = 0;
	/** Handwriting gesture result: gesture performed successfully. */
	public static final int HANDWRITING_GESTURE_RESULT_SUCCESS = 1;
	/** Handwriting gesture result: gestures are unsupported. */
	public static final int HANDWRITING_GESTURE_RESULT_UNSUPPORTED = 2;
	/** Handwriting gesture result: gesture performed but failed. */
	public static final int HANDWRITING_GESTURE_RESULT_FAILED = 3;
	/** Handwriting gesture result: gesture cancelled by the user. */
	public static final int HANDWRITING_GESTURE_RESULT_CANCELLED = 4;
	/** Handwriting gesture result: editor fell back to inserting text. */
	public static final int HANDWRITING_GESTURE_RESULT_FALLBACK = 5;

	/**
	 * Get <var>n</var> characters of text before the current cursor position.
	 *
	 * <p>This method may fail either if the input connection has become invalid
	 * (such as its process crashing) or the client is taking too long to
	 * respond with the text (it is given a couple seconds to return).
	 * In either case, a null is returned.
	 *
	 * @param n The expected length of the text.
	 * @param flags Supplies additional options controlling how the text is
	 * returned.  May be either 0 or {@link #GET_TEXT_WITH_STYLES}.
	 *
	 * @return Returns the text before the cursor position; the length of the
	 * returned text might be less than <var>n</var>.
	 */
	@Export
	public CharSequence getTextBeforeCursor(int n, int flags);

	/**
	 * Get <var>n</var> characters of text after the current cursor position.
	 *
	 * <p>This method may fail either if the input connection has become invalid
	 * (such as its process crashing) or the client is taking too long to
	 * respond with the text (it is given a couple seconds to return).
	 * In either case, a null is returned.
	 *
	 * @param n The expected length of the text.
	 * @param flags Supplies additional options controlling how the text is
	 * returned.  May be either 0 or {@link #GET_TEXT_WITH_STYLES}.
	 *
	 * @return Returns the text after the cursor position; the length of the
	 * returned text might be less than <var>n</var>.
	 */
	@Export
	public CharSequence getTextAfterCursor(int n, int flags);
	/**
	 * Gets the selected text, if any.
	 *
	 * <p>This method may fail if either the input connection has become
	 * invalid (such as its process crashing) or the client is taking too
	 * long to respond with the text (it is given a couple of seconds to return).
	 * In either case, a null is returned.
	 *
	 * @param flags Supplies additional options controlling how the text is
	 * returned.  May be either 0 or {@link #GET_TEXT_WITH_STYLES}.
	 * @return Returns the text that is currently selected, if any, or null if
	 * no text is selected.
	 */
	public CharSequence getSelectedText(int flags);
	/**
	 * Retrieve the current capitalization mode in effect at the current
	 * cursor position in the text.  See
	 * {@link android.text.TextUtils#getCapsMode TextUtils.getCapsMode} for
	 * more information.
	 *
	 * <p>This method may fail either if the input connection has become invalid
	 * (such as its process crashing) or the client is taking too long to
	 * respond with the text (it is given a couple seconds to return).
	 * In either case, a 0 is returned.
	 *
	 * @param reqModes The desired modes to retrieve, as defined by
	 * {@link android.text.TextUtils#getCapsMode TextUtils.getCapsMode}.  These
	 * constants are defined so that you can simply pass the current
	 * {@link EditorInfo#inputType TextBoxAttribute.contentType} value
	 * directly in to here.
	 *
	 * @return Returns the caps mode flags that are in effect.
	 */
	public int getCursorCapsMode(int reqModes);

	/**
	 * Retrieve the current text in the input connection's editor, and monitor
	 * for any changes to it.  This function returns with the current text,
	 * and optionally the input connection can send updates to the
	 * input method when its text changes.
	 *
	 * <p>This method may fail either if the input connection has become invalid
	 * (such as its process crashing) or the client is taking too long to
	 * respond with the text (it is given a couple seconds to return).
	 * In either case, a null is returned.
	 *
	 * @param request Description of how the text should be returned.
	 * @param flags Additional options to control the client, either 0 or
	 * {@link #GET_EXTRACTED_TEXT_MONITOR}.
	 *
	 * @return Returns an ExtractedText object describing the state of the
	 * text view and containing the extracted text itself.
	 */
	public ExtractedText getExtractedText(ExtractedTextRequest request,
	                                      int flags);

	/**
	 * Delete <var>beforeLength</var> characters of text before the current cursor
	 * position, and delete <var>afterLength</var> characters of text after the
	 * current cursor position, excluding composing text. Before and after refer
	 * to the order of the characters in the string, not to their visual representation.
	 *
	 *
	 * @param beforeLength The number of characters to be deleted before the
	 *        current cursor position.
	 * @param afterLength The number of characters to be deleted after the
	 *        current cursor position.
	 *
	 * @return Returns true on success, false if the input connection is no longer
	 * valid.
	 */
	@Export
	public boolean deleteSurroundingText(int beforeLength, int afterLength);
	/**
	 * Set composing text around the current cursor position with the given text,
	 * and set the new cursor position.  Any composing text set previously will
	 * be removed automatically.
	 *
	 * @param text The composing text with styles if necessary. If no style
	 *        object attached to the text, the default style for composing text
	 *        is used. See {#link android.text.Spanned} for how to attach style
	 *        object to the text. {#link android.text.SpannableString} and
	 *        {#link android.text.SpannableStringBuilder} are two
	 *        implementations of the interface {#link android.text.Spanned}.
	 * @param newCursorPosition The new cursor position around the text.  If
	 *        > 0, this is relative to the end of the text - 1; if <= 0, this
	 *        is relative to the start of the text.  So a value of 1 will
	 *        always advance you to the position after the full text being
	 *        inserted.  Note that this means you can't position the cursor
	 *        within the text, because the editor can make modifications to
	 *        the text you are providing so it is not possible to correctly
	 *        specify locations there.
	 *
	 * @return Returns true on success, false if the input connection is no longer
	 * valid.
	 */
	public boolean setComposingText(CharSequence text, int newCursorPosition);
	/**
	 * Mark a certain region of text as composing text. Any composing text set
	 * previously will be removed automatically. The default style for composing
	 * text is used.
	 *
	 * @param start the position in the text at which the composing region begins
	 * @param end the position in the text at which the composing region ends
	 * @return Returns true on success, false if the input connection is no longer
	 * valid.
	 */
	public boolean setComposingRegion(int start, int end);
	/**
	 * Have the text editor finish whatever composing text is currently
	 * active.  This simply leaves the text as-is, removing any special
	 * composing styling or other state that was around it.  The cursor
	 * position remains unchanged.
	 */
	public boolean finishComposingText();

	/**
	 * Commit text to the text box and set the new cursor position.
	 * Any composing text set previously will be removed
	 * automatically.
	 *
	 * @param text The committed text.
	 * @param newCursorPosition The new cursor position around the text.  If
	 *        > 0, this is relative to the end of the text - 1; if <= 0, this
	 *        is relative to the start of the text.  So a value of 1 will
	 *        always advance you to the position after the full text being
	 *        inserted.  Note that this means you can't position the cursor
	 *        within the text, because the editor can make modifications to
	 *        the text you are providing so it is not possible to correctly
	 *        specify locations there.
	 *
	 *
	 * @return Returns true on success, false if the input connection is no longer
	 * valid.
	 */
	@Export
	public boolean commitText(CharSequence text, int newCursorPosition);
	/**
	 * Commit a completion the user has selected from the possible ones
	 * previously reported to {@link InputMethodSession#displayCompletions
	 * InputMethodSession.displayCompletions()}.  This will result in the
	 * same behavior as if the user had selected the completion from the
	 * actual UI.
	 *
	 * @param text The committed completion.
	 *
	 * @return Returns true on success, false if the input connection is no longer
	 * valid.
	 */
	public boolean commitCompletion(CompletionInfo text);
	/**
	 * Commit a correction automatically performed on the raw user's input. A typical example would
	 * be to correct typos using a dictionary.
	 *
	 * @param correctionInfo Detailed information about the correction.
	 *
	 * @return True on success, false if the input connection is no longer valid.
	 */
	public boolean commitCorrection(CorrectionInfo correctionInfo);
	/**
	 * Set the selection of the text editor.  To set the cursor position,
	 * start and end should have the same value.
	 * @return Returns true on success, false if the input connection is no longer
	 * valid.
	 */
	public boolean setSelection(int start, int end);

	/**
	 * Have the editor perform an action it has said it can do.
	 *
	 * @param editorAction This must be one of the action constants for
	 * {@link EditorInfo#imeOptions EditorInfo.editorType}, such as
	 * {@link EditorInfo#IME_ACTION_GO EditorInfo.EDITOR_ACTION_GO}.
	 *
	 * @return Returns true on success, false if the input connection is no longer
	 * valid.
	 */
	public boolean performEditorAction(int editorAction);

	/**
	 * Perform a context menu action on the field.  The given id may be one of:
	 * {@link android.R.id#selectAll},
	 * {@link android.R.id#startSelectingText}, {@link android.R.id#stopSelectingText},
	 * {@link android.R.id#cut}, {@link android.R.id#copy},
	 * {@link android.R.id#paste}, {@link android.R.id#copyUrl},
	 * or {@link android.R.id#switchInputMethod}
	 */
	public boolean performContextMenuAction(int id);

	/**
	 * Tell the editor that you are starting a batch of editor operations.
	 * The editor will try to avoid sending you updates about its state
	 * until {@link #endBatchEdit} is called.
	 */
	public boolean beginBatchEdit();

	/**
	 * Tell the editor that you are done with a batch edit previously
	 * initiated with {@link #beginBatchEdit}.
	 */
	public boolean endBatchEdit();

	/**
	 * Send a key event to the process that is currently attached through
	 * this input connection.  The event will be dispatched like a normal
	 * key event, to the currently focused; this generally is the view that
	 * is providing this InputConnection, but due to the asynchronous nature
	 * of this protocol that can not be guaranteed and the focus may have
	 * changed by the time the event is received.
	 *
	 * <p>
	 * This method can be used to send key events to the application. For
	 * example, an on-screen keyboard may use this method to simulate a hardware
	 * keyboard. There are three types of standard keyboards, numeric (12-key),
	 * predictive (20-key) and ALPHA (QWERTY). You can specify the keyboard type
	 * by specify the device id of the key event.
	 *
	 * <p>
	 * You will usually want to set the flag
	 * {@link KeyEvent#FLAG_SOFT_KEYBOARD KeyEvent.FLAG_SOFT_KEYBOARD} on all
	 * key event objects you give to this API; the flag will not be set
	 * for you.
	 *
	 * <p>Note that it's discouraged to send such key events in normal operation;
	 * this is mainly for use with {@link android.text.InputType#TYPE_NULL} type
	 * text fields. Use the {@link #commitText} family of methods to send text
	 * to the application instead.
	 * @param event The key event.
	 *
	 * @return Returns true on success, false if the input connection is no longer
	 * valid.
	 *
	 * @see KeyEvent
	 * @see KeyCharacterMap#NUMERIC
	 * @see KeyCharacterMap#PREDICTIVE
	 * @see KeyCharacterMap#ALPHA
	 */
	public boolean sendKeyEvent(KeyEvent event);
	/**
	 * Clear the given meta key pressed states in the given input connection.
	 *
	 * @param states The states to be cleared, may be one or more bits as
	 * per {@link KeyEvent#getMetaState() KeyEvent.getMetaState()}.
	 *
	 * @return Returns true on success, false if the input connection is no longer
	 * valid.
	 */
	public boolean clearMetaKeyStates(int states);

	/**
	 * Called by the IME to tell the client when it switches between fullscreen
	 * and normal modes.  This will normally be called for you by the standard
	 * implementation of {@link android.inputmethodservice.InputMethodService}.
	 */
	public boolean reportFullscreenMode(boolean enabled);

	/**
	 * API to send private commands from an input method to its connected
	 * editor.  This can be used to provide domain-specific features that are
	 * only known between certain input methods and their clients.  Note that
	 * because the InputConnection protocol is asynchronous, you have no way
	 * to get a result back or know if the client understood the command; you
	 * can use the information in {@link EditorInfo} to determine if
	 * a client supports a particular command.
	 *
	 * @param action Name of the command to be performed.  This <em>must</em>
	 * be a scoped name, i.e. prefixed with a package name you own, so that
	 * different developers will not create conflicting commands.
	 * @param data Any data to include with the command.
	 * @return Returns true if the command was sent (whether or not the
	 * associated editor understood it), false if the input connection is no longer
	 * valid.
	 */
	public boolean performPrivateCommand(String action, Bundle data);

	/**
	 * Called by the system up to only once to notify that the system is about to invalidate
	 * connection between the input method and the application.
	 *
	 * <p><strong>Editor authors</strong>: You can clear all the nested batch edit right now and
	 * you no longer need to handle subsequent callbacks on this connection, including
	 * {@link #beginBatchEdit()}}.  Note that although the system tries to call this method whenever
	 * possible, there may be a chance that this method is not called in some exceptional
	 * situations.</p>
	 *
	 * <p>Note: This does nothing when called from input methods.</p>
	 */
	/**
	 * Handler on which IME callbacks for this connection run.
	 */
	Handler getHandler();

	/**
	 * Commit rich content (image, sticker, ...) from the IME.
	 * The default hollow connection accepts nothing; editors
	 * with rich-content support override it.
	 */
	boolean commitContent(InputContentInfo inputContentInfo, int inputContentInfoFlags,
	                      Bundle opts);

	/**
	 * Delete surrounding text measured in Unicode code points.
	 */
	boolean deleteSurroundingTextInCodePoints(int beforeLength, int afterLength);

	/**
	 * Request cursor anchor updates. Returns false when the
	 * editor does not report cursor anchors (the common case
	 * until the native keyboard path needs them).
	 */
	boolean requestCursorUpdates(int cursorUpdateMode);

	/**
	 * Cursor update request with an explicit new cursor
	 * position; delegates to the single-argument form.
	 */
	default boolean requestCursorUpdates(int cursorUpdateMode, int newCursorPosition) {
		return requestCursorUpdates(cursorUpdateMode);
	}

	/**
	 * Commit text with attributes; attribute-aware editors
	 * override, the default drops the attributes.
	 */
	default boolean commitText(CharSequence text, int newCursorPosition, TextAttribute attr) {
		return commitText(text, newCursorPosition);
	}

	/**
	 * Set composing text with attributes; see commitText.
	 */
	default boolean setComposingText(CharSequence text, int newCursorPosition, TextAttribute attr) {
		return setComposingText(text, newCursorPosition);
	}

	/**
	 * Set the composing region with attributes; see commitText.
	 */
	default boolean setComposingRegion(int start, int end, TextAttribute attr) {
		return setComposingRegion(start, end);
	}

	/**
	 * Replace the range [start, end) with text, placing the
	 * cursor according to newCursorPosition relative to the
	 * replaced range. Default implementation selects the
	 * range and commits over it.
	 */
	default boolean replaceText(int start, int end, CharSequence text,
	                            int newCursorPosition, TextAttribute attr) {
		if (start < 0 || end < start)
			return false;
		if (!setSelection(start, end))
			return false;
		return commitText(text, newCursorPosition);
	}

	/**
	 * Surrounding text window around the cursor. The offset
	 * is the document index where the returned window starts
	 * when the editor can report it (via extracted text);
	 * otherwise it is relative to the selection start.
	 */
	default SurroundingText getSurroundingText(int beforeLength, int afterLength, int flags) {
		CharSequence before = getTextBeforeCursor(Math.max(0, beforeLength), flags);
		CharSequence selected = getSelectedText(flags);
		CharSequence after = getTextAfterCursor(Math.max(0, afterLength), flags);
		StringBuilder builder = new StringBuilder();
		if (before != null)
			builder.append(before);
		int selectionStart = builder.length();
		if (selected != null)
			builder.append(selected);
		int selectionEnd = builder.length();
		if (after != null)
			builder.append(after);
		int offset = 0;
		ExtractedText extracted = getExtractedText(new ExtractedTextRequest(), 0);
		if (extracted != null && extracted.selectionStart >= 0)
			offset = extracted.selectionStart - selectionStart;
		return new SurroundingText(builder, selectionStart, selectionEnd, offset);
	}

	/**
	 * Capture a snapshot of the current editor state.
	 */
	default TextSnapshot takeSnapshot() {
		ExtractedText extracted = getExtractedText(new ExtractedTextRequest(), 0);
		if (extracted != null && extracted.text != null) {
			int windowStart = extracted.partialStartOffset >= 0
				? extracted.partialStartOffset : extracted.startOffset;
			SurroundingText surrounding = new SurroundingText(extracted.text,
				extracted.selectionStart - windowStart,
				extracted.selectionEnd - windowStart, windowStart);
			int compositionStart = extracted.partialStartOffset >= 0
				? 0 : extracted.selectionStart - windowStart;
			int compositionEnd = extracted.partialEndOffset >= 0
				? extracted.partialEndOffset - windowStart : compositionStart;
			return new TextSnapshot(surrounding, getCursorCapsMode(0),
				compositionStart, compositionEnd);
		}
		SurroundingText surrounding = getSurroundingText(1000, 1000, 0);
		return new TextSnapshot(surrounding, getCursorCapsMode(0),
			surrounding.getSelectionStart(), surrounding.getSelectionEnd());
	}

	/**
	 * Ask the editor to spell-check. No spell checker is
	 * wired into the hollow connection, so this is false.
	 */
	default boolean performSpellCheck() {
		return false;
	}

	/**
	 * Whether the IME consumes input directly. Default false.
	 */
	default boolean setImeConsumesInput(boolean consumesInput) {
		return false;
	}

	/**
	 * Preview a handwriting gesture. No recognizer exists in
	 * ATL yet, so previews are refused.
	 */
	default boolean previewHandwritingGesture(PreviewableHandwritingGesture gesture,
	                                          CancellationSignal cancellationSignal) {
		return false;
	}

	/**
	 * Perform a handwriting gesture, reporting the
	 * unsupported result on the given executor.
	 */
	default void performHandwritingGesture(final HandwritingGesture gesture,
	                                       final Executor executor,
	                                       final IntConsumer resultCallback) {
		if (executor != null && resultCallback != null) {
			executor.execute(new Runnable() {
				public void run() {
					resultCallback.accept(HANDWRITING_GESTURE_RESULT_UNSUPPORTED);
				}
			});
		}
	}

	/**
	 * Request bounds of text in a rectangle. No bounds are
	 * reported by the hollow connection.
	 */
	default void requestTextBoundsInfo(RectF rect, final Executor executor,
	                                   final Consumer<List<RectF>> callback) {
		if (executor != null && callback != null) {
			executor.execute(new Runnable() {
				public void run() {
					callback.accept(Collections.<RectF>emptyList());
				}
			});
		}
	}

	void closeConnection();
}
