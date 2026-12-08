/**
 * Copyright (c) 2010, The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package android.content;
import android.net.Uri;
import android.os.Handler;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Interface to the clipboard service, for placing and retrieving text in
 * the global clipboard.
 *
 * <p>
 * You do not instantiate this class directly; instead, retrieve it through
 * {@link android.content.Context#getSystemService}.
 *
 * <p>
 * The ClipboardManager API itself is very simple: it consists of methods
 * to atomically get and set the current primary clipboard data.  That data
 * is expressed as a {@link ClipData} object, which defines the protocol
 * for data exchange between applications.
 *
 * <div class="special reference">
 * <h3>Developer Guides</h3>
 * <p>For more information about using the clipboard framework, read the
 * <a href="{@docRoot}guide/topics/clipboard/copy-paste.html">Copy and Paste</a>
 * developer guide.</p>
 * </div>
 *
 * @see android.content.Context#getSystemService
 */
public class ClipboardManager extends android.text.ClipboardManager {
	static final int MSG_REPORT_PRIMARY_CLIP_CHANGED = 1;

	public interface OnPrimaryClipChangedListener {
		void onPrimaryClipChanged();
	}

	private static final String MIME_TEXT = "text/plain;charset=utf-8";
	private static final String MIME_HTML = "text/html";
	private static final String MIME_URILIST = "text/uri-list";
	private static final long POLL_INTERVAL_MS = 500;

	private final Context context;
	private final Handler handler;
	private final List<OnPrimaryClipChangedListener> listeners =
		new ArrayList<OnPrimaryClipChangedListener>();
	private final Runnable pollRunnable = new Runnable() {
		public void run() {
			pollClipboard();
			if (!listeners.isEmpty())
				handler.postDelayed(this, POLL_INTERVAL_MS);
		}
	};
	private String lastSignature;

	public ClipboardManager(Context context, Handler handler) {
		this.context = context;
		this.handler = handler != null ? handler : new Handler();
	}

	public ClipboardManager() {
		this.context = null;
		this.handler = new Handler();
	}

	public void setPrimaryClip(ClipData clip) {
		if (clip == null) {
			native_clear_clipboard();
			return;
		}
		String text = null;
		String html = null;
		StringBuilder uris = null;
		for (int i = 0; i < clip.getItemCount(); i++) {
			ClipData.Item item = clip.getItemAt(i);
			if (item.getText() != null && text == null)
				text = item.getText().toString();
			if (item.getHtmlText() != null && html == null)
				html = item.getHtmlText().toString();
			if (item.getUri() != null) {
				if (uris == null)
					uris = new StringBuilder();
				uris.append(item.getUri().toString()).append("\r\n");
			}
		}
		if (text == null && html == null && uris == null)
			text = clip.text != null ? clip.text : "";
		if (html == null && uris == null) {
			native_set_clipboard(text != null ? text : "");
		} else {
			native_set_clipboard_rich(text, html, uris != null ? uris.toString() : null);
		}
	}

	public ClipData getPrimaryClip() {
		String[] formats = native_get_clipboard_formats();
		if (formats == null || formats.length == 0)
			return null;
		List<String> mimes = new ArrayList<String>();
		boolean hasText = false;
		boolean hasHtml = false;
		boolean hasUriList = false;
		for (String format : formats) {
			String base = baseMime(format);
			if (base.startsWith("text/plain"))
				hasText = true;
			else if (MIME_HTML.equals(base))
				hasHtml = true;
			else if (MIME_URILIST.equals(base))
				hasUriList = true;
			if (!mimes.contains(base))
				mimes.add(base);
		}
		ClipDescription description = new ClipDescription(
			null, mimes.toArray(new String[mimes.size()]));
		ClipData clip = null;
		if (hasUriList) {
			String list = readFormatAsString(MIME_URILIST);
			if (list != null) {
				for (String line : list.split("\\r\\n|\\n")) {
					String trimmed = line.trim();
					if (trimmed.isEmpty())
						continue;
					Uri uri = Uri.parse(trimmed);
					if (clip == null)
						clip = new ClipData(description, new ClipData.Item(uri));
					else
						clip.addItem(null, new ClipData.Item(uri));
				}
			}
		}
		String text = hasText ? readFormatAsString(MIME_TEXT) : null;
		String html = hasHtml ? readFormatAsString(MIME_HTML) : null;
		if (text != null || html != null) {
			ClipData.Item item = new ClipData.Item(
				text != null ? text : html, html, null, null);
			// Preserve the plain-text item separately when both exist.
			if (text != null && html != null) {
				item = new ClipData.Item(text, ClipDescription.MIMETYPE_TEXT_PLAIN, null, null);
				ClipData.Item htmlItem = new ClipData.Item(null, html, null, null);
				if (clip == null)
					clip = new ClipData(description, item);
				else
					clip.addItem(null, item);
				clip.addItem(null, htmlItem);
			} else if (clip == null) {
				clip = new ClipData(description, item);
			} else {
				clip.addItem(null, item);
			}
		}
		if (clip == null) {
			// Formats exist but none readable as text/uri
			// (e.g. image-only clip): surface description with
			// a single empty item, like AOSP does.
			clip = new ClipData(description,
				new ClipData.Item((CharSequence) null, (String) null, null, null));
		}
		return clip;
	}

	public ClipDescription getPrimaryClipDescription() {
		String[] formats = native_get_clipboard_formats();
		if (formats == null || formats.length == 0)
			return null;
		List<String> mimes = new ArrayList<String>();
		for (String format : formats) {
			String base = baseMime(format);
			if (!mimes.contains(base))
				mimes.add(base);
		}
		return new ClipDescription(null, mimes.toArray(new String[mimes.size()]));
	}

	public boolean hasPrimaryClip() {
		String[] formats = native_get_clipboard_formats();
		return formats != null && formats.length > 0;
	}

	public void addPrimaryClipChangedListener(OnPrimaryClipChangedListener what) {
		if (what == null)
			return;
		boolean wasEmpty;
		synchronized (listeners) {
			wasEmpty = listeners.isEmpty();
			if (!listeners.contains(what))
				listeners.add(what);
		}
		if (wasEmpty) {
			lastSignature = currentSignature();
			handler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
		}
	}

	public void removePrimaryClipChangedListener(OnPrimaryClipChangedListener what) {
		boolean becameEmpty;
		synchronized (listeners) {
			listeners.remove(what);
			becameEmpty = listeners.isEmpty();
		}
		if (becameEmpty)
			handler.removeCallbacks(pollRunnable);
	}

	private void pollClipboard() {
		String signature = currentSignature();
		if (signature != null && !signature.equals(lastSignature)) {
			lastSignature = signature;
			firePrimaryClipChanged();
		}
	}

	private String currentSignature() {
		try {
			String[] formats = native_get_clipboard_formats();
			StringBuilder builder = new StringBuilder();
			if (formats != null) {
				for (String format : formats)
					builder.append(format).append(';');
			}
			builder.append('|');
			String text = readFormatAsString(MIME_TEXT);
			builder.append(text != null ? text : "");
			return builder.toString();
		} catch (Exception e) {
			return null;
		}
	}

	private void firePrimaryClipChanged() {
		List<OnPrimaryClipChangedListener> snapshot;
		synchronized (listeners) {
			snapshot = new ArrayList<OnPrimaryClipChangedListener>(listeners);
		}
		for (OnPrimaryClipChangedListener listener : snapshot)
			listener.onPrimaryClipChanged();
	}

	private static String baseMime(String format) {
		int semi = format.indexOf(';');
		return (semi >= 0 ? format.substring(0, semi) : format).trim();
	}

	private static String readFormatAsString(String mime) {
		byte[] data = native_read_clipboard_format(mime);
		if (data == null)
			return null;
		return new String(data, StandardCharsets.UTF_8);
	}

	public CharSequence getText() {
		ClipData clip = getPrimaryClip();
		return clip != null ? clip.coerceToText(context) : null;
	}

	public void setText(CharSequence text) {
		setPrimaryClip(ClipData.newPlainText(null, text));
	}

	public boolean hasText() {
		ClipDescription description = getPrimaryClipDescription();
		return description != null
			&& (description.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN)
				|| description.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML));
	}

	void reportPrimaryClipChanged() {
		lastSignature = currentSignature();
		firePrimaryClipChanged();
	}

	public static native void native_set_clipboard(String text);

	public static native String[] native_get_clipboard_formats();

	public static native byte[] native_read_clipboard_format(String mime);

	public static native void native_set_clipboard_rich(String text, String html, String urilist);

	public static native void native_clear_clipboard();
}
