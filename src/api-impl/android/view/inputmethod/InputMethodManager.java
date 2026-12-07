package android.view.inputmethod;

import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.ResultReceiver;
import android.view.KeyEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/* Manager for ATL's soft keyboard. Interim state: only the
 * built-in native keyboard is wired into showSoftInput
 * today, so switching/picker/shortcut APIs answer with the
 * values that wiring makes true (no next method, no
 * shortcuts, picker has nothing to pick) and the method
 * list contains the built-in keyboard. The pluggable IME
 * framework (oncroc ticket 312: bind lifecycle, subtype
 * discovery from APK meta-data, IME window hosting, picker
 * and switching UI) replaces this interim state, so users
 * can install and pick any keyboard they want; nothing
 * here fakes that support before it exists. Show/hide
 * state is tracked process-wide (AOSP's manager is a
 * singleton too)
 * with SHOW_FORCED / HIDE_IMPLICIT_ONLY semantics and
 * ResultReceiver result codes. Stylus handwriting is
 * reported unsupported throughout. State-pulling updates
 * (selection, cursor, extracted text, completions) are
 * no-ops because the native keyboard reads the active
 * InputConnection directly on each key. */
public class InputMethodManager {

	public static final int SHOW_IMPLICIT = 1;
	public static final int SHOW_FORCED = 2;

	public static final int HIDE_IMPLICIT_ONLY = 1;
	public static final int HIDE_NOT_ALWAYS = 2;

	public static final int RESULT_UNCHANGED_SHOWN = 0;
	public static final int RESULT_UNCHANGED_HIDDEN = 1;
	public static final int RESULT_SHOWN = 2;
	public static final int RESULT_HIDDEN = 3;

	public static final int HANDWRITING_DELEGATE_FLAG_HOME_DELEGATOR_ALLOWED = 1;

	private static final String IME_ID = "oncroc.atlkb/.ATLKeyboardService";
	private static final String IME_PACKAGE = "oncroc.atlkb";

	private static long im_context = nativeInit();
	private static View activeView;
	private static boolean softInputShown;
	private static boolean softInputForced;
	private static InputMethodSubtype currentSubtype;
	private static final Map<String, InputMethodSubtype[]> additionalSubtypes =
		new HashMap<String, InputMethodSubtype[]>();

	public boolean hideSoftInputFromWindow(IBinder windowToken, int flags) {
		return hideSoftInputFromWindow(windowToken, flags, null);
	}

	public boolean hideSoftInputFromWindow(IBinder windowToken, int flags,
	                                       ResultReceiver resultReceiver) {
		if (!softInputShown) {
			deliverResult(resultReceiver, RESULT_UNCHANGED_HIDDEN);
			return false;
		}
		if ((flags & HIDE_IMPLICIT_ONLY) != 0 && softInputForced) {
			deliverResult(resultReceiver, RESULT_UNCHANGED_SHOWN);
			return true;
		}
		nativeHideSoftInput(im_context);
		softInputShown = false;
		softInputForced = false;
		activeView = null;
		deliverResult(resultReceiver, RESULT_HIDDEN);
		return true;
	}

	public void hideSoftInputFromInputMethod(IBinder token, int flags) {
		hideSoftInputFromWindow(token, flags, null);
	}

	public boolean showSoftInput(View view, int flags) {
		return showSoftInput(view, flags, null);
	}

	public boolean showSoftInput(View view, int flags, ResultReceiver resultReceiver) {
		if (view == null) {
			deliverResult(resultReceiver, RESULT_UNCHANGED_HIDDEN);
			return false;
		}
		boolean shown = bindAndShow(view);
		if (!shown) {
			deliverResult(resultReceiver, RESULT_UNCHANGED_HIDDEN);
			return false;
		}
		boolean wasShown = softInputShown;
		softInputShown = true;
		if ((flags & SHOW_FORCED) != 0)
			softInputForced = true;
		else if (!wasShown)
			softInputForced = false;
		deliverResult(resultReceiver, wasShown ? RESULT_UNCHANGED_SHOWN : RESULT_SHOWN);
		return true;
	}

	public void showSoftInputFromInputMethod(IBinder token, int flags) {
		if (activeView != null)
			showSoftInput(activeView, flags, null);
	}

	public void toggleSoftInput(int showFlags, int hideFlags) {
		toggleSoftInputFromWindow(null, showFlags, hideFlags);
	}

	public void toggleSoftInputFromWindow(IBinder windowToken, int showFlags, int hideFlags) {
		if (softInputShown)
			hideSoftInputFromWindow(windowToken, hideFlags, null);
		else if (activeView != null)
			showSoftInput(activeView, showFlags, null);
	}

	private boolean bindAndShow(View view) {
		if (view != activeView) {
			EditorInfo outAttrs = new EditorInfo();
			InputConnection ic = view.onCreateInputConnection(outAttrs);
			if (ic == null)
				return false;
			activeView = view;
			return nativeShowSoftInput(im_context, view.widget, ic, outAttrs.inputType);
		}
		EditorInfo outAttrs = new EditorInfo();
		InputConnection ic = view.onCreateInputConnection(outAttrs);
		return nativeShowSoftInput(im_context, view.widget, ic, outAttrs.inputType);
	}

	private void deliverResult(ResultReceiver receiver, int resultCode) {
		if (receiver != null)
			receiver.send(resultCode, null);
	}

	public boolean isActive() {
		return activeView != null;
	}

	public boolean isActive(View view) {
		return activeView == view;
	}

	public boolean isAcceptingText() {
		return activeView != null;
	}

	public boolean isWatchingCursor(View view) {
		return activeView == view;
	}

	public boolean isFullscreenMode() {
		return false;
	}

	public void viewClicked(View view) {
		if (view != null && view != activeView) {
			// Bind without showing, so a later show (or the
			// native keyboard if it appears) targets this
			// editor; mirrors AOSP's focus tracking.
			EditorInfo outAttrs = new EditorInfo();
			if (view.onCreateInputConnection(outAttrs) != null)
				activeView = view;
		}
		if (softInputShown && activeView == view)
			bindAndShow(view);
	}

	public void restartInput(View view) {
		if (view != null && view == activeView && softInputShown)
			bindAndShow(view);
	}

	public void invalidateInput(View view) {
		restartInput(view);
	}

	public void updateSelection(View view, int selStart, int selEnd,
	                            int candidatesStart, int candidatesEnd) {
	}

	public void updateCursor(View view, int left, int top, int right, int bottom) {
	}

	public void updateCursorAnchorInfo(View view, CursorAnchorInfo cursorAnchorInfo) {
	}

	public void updateExtractedText(View view, ExtractedText extractedText) {
	}

	public void displayCompletions(View view, CompletionInfo[] completions) {
	}

	public void sendAppPrivateCommand(View view, String action, Bundle data) {
	}

	public void dispatchKeyEventFromInputMethod(View view, KeyEvent event) {
		if (view != null && event != null)
			view.dispatchKeyEvent(event);
	}

	private static InputMethodInfo builtInInfo() {
		InputMethodInfo info = new InputMethodInfo(
			IME_ID, IME_PACKAGE, "ATL Keyboard", null);
		info.addSubtype(currentSubtype());
		return info;
	}

	private static InputMethodSubtype currentSubtype() {
		if (currentSubtype == null) {
			String tag = Locale.getDefault().toLanguageTag();
			currentSubtype = new InputMethodSubtype(0, 0, tag, "keyboard", null, false, false);
		}
		return currentSubtype;
	}

	public List<InputMethodInfo> getInputMethodList() {
		List<InputMethodInfo> list = new ArrayList<InputMethodInfo>();
		list.add(builtInInfo());
		return list;
	}

	public List<InputMethodInfo> getEnabledInputMethodList() {
		return getInputMethodList();
	}

	public InputMethodInfo getCurrentInputMethodInfo() {
		return builtInInfo();
	}

	public InputMethodSubtype getCurrentInputMethodSubtype() {
		return currentSubtype();
	}

	public InputMethodSubtype getLastInputMethodSubtype() {
		return currentSubtype();
	}

	public List<InputMethodSubtype> getEnabledInputMethodSubtypeList(
	        InputMethodInfo imeInfo, boolean allowImplicitlyEnabledSubtypes) {
		if (imeInfo != null && IME_ID.equals(imeInfo.getId()))
			return Collections.singletonList(currentSubtype());
		return Collections.emptyList();
	}

	public boolean setCurrentInputMethodSubtype(InputMethodSubtype subtype) {
		if (subtype == null)
			return false;
		currentSubtype = subtype;
		return true;
	}

	public Map<InputMethodInfo, List<InputMethodSubtype>> getShortcutInputMethodsAndSubtypes() {
		return new HashMap<InputMethodInfo, List<InputMethodSubtype>>();
	}

	public void setAdditionalInputMethodSubtypes(String imeId, InputMethodSubtype[] subtypes) {
		if (imeId != null)
			additionalSubtypes.put(imeId, subtypes);
	}

	public void setExplicitlyEnabledInputMethodSubtypes(String imeId, int[] subtypeIds) {
		// The built-in keyboard has a single implicitly
		// enabled subtype; explicit enablement changes
		// nothing observable.
	}

	public void setInputMethod(IBinder token, String id) {
		// Single built-in IME: switching to it is a no-op,
		// switching away is impossible.
	}

	public void setInputMethodAndSubtype(IBinder token, String id, InputMethodSubtype subtype) {
		if (subtype != null)
			currentSubtype = subtype;
	}

	public boolean switchToNextInputMethod(IBinder token, boolean onlyCurrent) {
		return false;
	}

	public boolean switchToLastInputMethod(IBinder token) {
		return false;
	}

	public boolean shouldOfferSwitchingToNextInputMethod(IBinder token) {
		return false;
	}

	public void showInputMethodPicker() {
		// One input method installed: nothing to pick.
	}

	public void showInputMethodAndSubtypeEnabler(String imeId) {
		// No settings UI for the built-in keyboard.
	}

	public void showStatusIcon(IBinder token, String packageName, int iconId) {
	}

	public void hideStatusIcon(IBinder token) {
	}

	public boolean isInputMethodSuppressingSpellChecker() {
		return false;
	}

	/* Stylus handwriting: no recognizer is wired up, so
	 * every entry point reports unsupported. */
	public boolean isStylusHandwritingAvailable() {
		return false;
	}

	public boolean isConnectionlessStylusHandwritingAvailable() {
		return false;
	}

	public void prepareStylusHandwritingDelegation(View view) {
	}

	public void prepareStylusHandwritingDelegation(View view, String delegateFlag) {
	}

	public boolean acceptStylusHandwritingDelegation(View view) {
		return false;
	}

	public boolean acceptStylusHandwritingDelegation(View view, String delegateFlag) {
		return false;
	}

	public void acceptStylusHandwritingDelegation(View view, String delegateFlag, int flags,
	                                              Executor executor, Consumer<Integer> callback) {
		if (callback != null && executor != null)
			executor.execute(new Runnable() {
				public void run() {
					callback.accept(ConnectionlessHandwritingCallback
						.CONNECTIONLESS_HANDWRITING_ERROR_UNSUPPORTED);
				}
			});
	}

	public void acceptStylusHandwritingDelegation(View view, String delegateFlag,
	                                              Executor executor, Consumer<Integer> callback) {
		acceptStylusHandwritingDelegation(view, delegateFlag,
			HANDWRITING_DELEGATE_FLAG_HOME_DELEGATOR_ALLOWED, executor, callback);
	}

	public void startStylusHandwriting(View view) {
	}

	public void startConnectionlessStylusHandwriting(View view, CursorAnchorInfo cursorAnchorInfo,
	                                                 Executor executor,
	                                                 ConnectionlessHandwritingCallback callback) {
		reportHandwritingUnsupported(executor, callback);
	}

	public void startConnectionlessStylusHandwritingForDelegation(View view,
	                                                 CursorAnchorInfo cursorAnchorInfo,
	                                                 String delegateFlag, Executor executor,
	                                                 ConnectionlessHandwritingCallback callback) {
		reportHandwritingUnsupported(executor, callback);
	}

	public void startConnectionlessStylusHandwritingForDelegation(View view,
	                                                 CursorAnchorInfo cursorAnchorInfo,
	                                                 Executor executor,
	                                                 ConnectionlessHandwritingCallback callback) {
		reportHandwritingUnsupported(executor, callback);
	}

	private void reportHandwritingUnsupported(final Executor executor,
	                                          final ConnectionlessHandwritingCallback callback) {
		if (callback == null)
			return;
		Runnable report = new Runnable() {
			public void run() {
				callback.onError(ConnectionlessHandwritingCallback
					.CONNECTIONLESS_HANDWRITING_ERROR_UNSUPPORTED);
			}
		};
		if (executor != null)
			executor.execute(report);
		else
			new Handler().post(report);
	}

	private static native long nativeInit();
	private native boolean nativeShowSoftInput(long im_context, long widget, InputConnection ic, int inputType);
	private native void nativeHideSoftInput(long im_context);
}
