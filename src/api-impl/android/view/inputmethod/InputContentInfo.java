package android.view.inputmethod;

import android.content.ClipDescription;
import android.net.Uri;
import android.os.Parcel;
import android.os.Parcelable;

/* Rich content (image, sticker, ...) handed from an IME to
 * an editor. Permission request/release are no-ops here:
 * granting read access to the content URI is framework
 * work that belongs with the daemon permission broker,
 * and no IME is wired in yet (see the pluggable-IME
 * ticket). */
public final class InputContentInfo implements Parcelable {

	private final Uri contentUri;
	private final ClipDescription description;
	private final Uri linkUri;

	public InputContentInfo(Uri contentUri, ClipDescription description) {
		this(contentUri, description, null);
	}

	public InputContentInfo(Uri contentUri, ClipDescription description, Uri linkUri) {
		this.contentUri = contentUri;
		this.description = description;
		this.linkUri = linkUri;
	}

	private InputContentInfo(Parcel in) {
		String uriString = in.readString();
		contentUri = uriString != null ? Uri.parse(uriString) : null;
		// ATL ClipDescription is not Parcelable yet, so the
		// description does not survive parceling.
		description = null;
		String linkString = in.readString();
		linkUri = linkString != null ? Uri.parse(linkString) : null;
	}

	public Uri getContentUri() {
		return contentUri;
	}

	public ClipDescription getDescription() {
		return description;
	}

	public Uri getLinkUri() {
		return linkUri;
	}

	public void requestPermission() {
	}

	public void releasePermission() {
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public void writeToParcel(Parcel out, int flags) {
		out.writeString(contentUri != null ? contentUri.toString() : null);
		out.writeString(linkUri != null ? linkUri.toString() : null);
	}

	public static final Parcelable.Creator<InputContentInfo> CREATOR =
		new Parcelable.Creator<InputContentInfo>() {
			public InputContentInfo createFromParcel(Parcel in) {
				return new InputContentInfo(in);
			}

			public InputContentInfo[] newArray(int size) {
				return new InputContentInfo[size];
			}
		};
}
