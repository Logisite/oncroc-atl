package android.content;

import android.net.Uri;
import java.util.ArrayList;
import java.util.List;

/* A piece of clipboard data: a description plus one or
 * more items (text, HTML, URI, or intent). Storage is real
 * now; coercion to text follows AOSP's precedence. */
public class ClipData {

	public static class Item {
		private CharSequence text;
		private CharSequence htmlText;
		private String mimeType;
		private Intent intent;
		private Uri uri;

		public Item(Uri uri) {
			this.uri = uri;
		}

		public Item(CharSequence text, String mimeType, Intent intent, Uri uri) {
			this.text = text;
			this.mimeType = mimeType;
			this.intent = intent;
			this.uri = uri;
		}

		Item(CharSequence text, CharSequence htmlText, Intent intent, Uri uri) {
			this.text = text;
			this.htmlText = htmlText;
			this.intent = intent;
			this.uri = uri;
		}

		public CharSequence getText() {
			return text;
		}

		public CharSequence getHtmlText() {
			return htmlText;
		}

		public Intent getIntent() {
			return intent;
		}

		public Uri getUri() {
			return uri;
		}

		@Override
		public String toString() {
			StringBuilder builder = new StringBuilder("ClipData.Item{");
			if (text != null)
				builder.append("text=").append(text).append(' ');
			if (htmlText != null)
				builder.append("htmlText=").append(htmlText).append(' ');
			if (intent != null)
				builder.append("intent=").append(intent).append(' ');
			if (uri != null)
				builder.append("uri=").append(uri);
			return builder.append('}').toString();
		}
	}

	private final ClipDescription description;
	private final List<Item> items = new ArrayList<Item>();

	// Retained for ATL-internal callers that used the field
	// directly before items became real storage.
	String text;

	public ClipData(ClipDescription description, Item item) {
		this.description = description;
		if (item != null) {
			items.add(item);
			if (item.text != null)
				text = item.text.toString();
			else if (item.uri != null)
				text = item.uri.toString();
		}
	}

	public ClipData(CharSequence text, String[] mimeTypes, Item item) {
		this.description = new ClipDescription(null, mimeTypes);
		if (item != null) {
			items.add(item);
			if (item.text != null)
				this.text = item.text.toString();
		}
		if (this.text == null && text != null)
			this.text = text.toString();
	}

	public static ClipData newPlainText(CharSequence label, CharSequence text) {
		Item item = new Item(text, ClipDescription.MIMETYPE_TEXT_PLAIN, null, null);
		ClipData clip = new ClipData(
			new ClipDescription(label, new String[] {ClipDescription.MIMETYPE_TEXT_PLAIN}), item);
		clip.text = text != null ? text.toString() : null;
		return clip;
	}

	public static ClipData newHtmlText(CharSequence label, CharSequence text, CharSequence html) {
		Item item = new Item(text, html, null, null);
		return new ClipData(new ClipDescription(label,
			new String[] {ClipDescription.MIMETYPE_TEXT_HTML}), item);
	}

	public static ClipData newRawUri(CharSequence label, Uri uri) {
		ClipData clip = new ClipData(new ClipDescription(label,
			new String[] {ClipDescription.MIMETYPE_TEXT_URILIST}), new Item(uri));
		clip.text = uri != null ? uri.toString() : null;
		return clip;
	}

	public static ClipData newUri(ContentResolver resolver, CharSequence label, Uri uri) {
		ClipData clip = new ClipData(new ClipDescription(label,
			new String[] {ClipDescription.MIMETYPE_TEXT_URILIST}), new Item(uri));
		clip.text = uri != null ? uri.toString() : null;
		return clip;
	}

	public static ClipData newIntent(ContentResolver resolver, CharSequence label, Intent intent) {
		Item item = new Item(null, ClipDescription.MIMETYPE_TEXT_INTENT, intent, null);
		return new ClipData(new ClipDescription(label,
			new String[] {ClipDescription.MIMETYPE_TEXT_INTENT}), item);
	}

	public void addItem(ContentResolver resolver, Item item) {
		if (item != null)
			items.add(item);
	}

	public void addItem(Item item) {
		if (item != null)
			items.add(item);
	}

	public Item getItemAt(int index) {
		return items.get(index);
	}

	public int getItemCount() {
		return items.size();
	}

	public ClipDescription getDescription() {
		return description;
	}

	/**
	 * Try to coerce this clip to text: first text item wins,
	 * then HTML stripped to plain text, then a URI rendered
	 * as its string. Returns null when nothing coerces.
	 */
	public CharSequence coerceToText(Context context) {
		for (Item item : items) {
			if (item.text != null)
				return item.text;
		}
		for (Item item : items) {
			if (item.htmlText != null) {
				String stripped = android.text.Html.fromHtml(item.htmlText.toString())
					.toString();
				return stripped;
			}
		}
		for (Item item : items) {
			if (item.uri != null)
				return item.uri.toString();
		}
		return text;
	}
}
