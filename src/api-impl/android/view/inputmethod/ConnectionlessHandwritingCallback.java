package android.view.inputmethod;

/** Callbacks for connectionless stylus handwriting sessions. */
public interface ConnectionlessHandwritingCallback {

	int CONNECTIONLESS_HANDWRITING_ERROR_NO_TEXT_RECOGNIZED = 0;
	int CONNECTIONLESS_HANDWRITING_ERROR_UNSUPPORTED = 1;
	int CONNECTIONLESS_HANDWRITING_ERROR_OTHER = 2;

	void onError(int errorCode);

	void onResult(CharSequence result);
}
