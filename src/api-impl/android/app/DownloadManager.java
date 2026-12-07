package android.app;

import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.util.Slog;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/* DownloadManager is the app-facing end of the system download
 * service. Transfers run in oncrocd (the daemon broker), so
 * this class stores request fields faithfully and forwards
 * enqueue/query/remove over OncrocBridge; without a daemon
 * session there is no broker and calls degrade to logged
 * no-ops, the same way standalone ATL keeps its legacy paths
 * elsewhere. */
public class DownloadManager {

	public static final String ACTION_DOWNLOAD_COMPLETE = "android.intent.action.DOWNLOAD_COMPLETE";
	public static final String ACTION_NOTIFICATION_CLICKED = "android.intent.action.DOWNLOAD_NOTIFICATION_CLICKED";
	public static final String ACTION_VIEW_DOWNLOADS = "android.intent.action.VIEW_DOWNLOADS";

	public static final String COLUMN_BYTES_DOWNLOADED_SO_FAR = "bytes_so_far";
	public static final String COLUMN_DESCRIPTION = "description";
	public static final String COLUMN_ID = "_id";
	public static final String COLUMN_LAST_MODIFIED_TIMESTAMP = "last_modified_timestamp";
	public static final String COLUMN_LOCAL_FILENAME = "local_filename";
	public static final String COLUMN_LOCAL_URI = "local_uri";
	public static final String COLUMN_MEDIAPROVIDER_URI = "mediaprovider_uri";
	public static final String COLUMN_MEDIA_TYPE = "media_type";
	public static final String COLUMN_REASON = "reason";
	public static final String COLUMN_STATUS = "status";
	public static final String COLUMN_TITLE = "title";
	public static final String COLUMN_TOTAL_SIZE_BYTES = "total_size";
	public static final String COLUMN_URI = "uri";

	public static final int ERROR_CANNOT_RESUME = 1008;
	public static final int ERROR_DEVICE_NOT_FOUND = 1007;
	public static final int ERROR_FILE_ALREADY_EXISTS = 1009;
	public static final int ERROR_FILE_ERROR = 1001;
	public static final int ERROR_HTTP_DATA_ERROR = 1004;
	public static final int ERROR_INSUFFICIENT_SPACE = 1006;
	public static final int ERROR_TOO_MANY_REDIRECTS = 1005;
	public static final int ERROR_UNHANDLED_HTTP_CODE = 1002;
	public static final int ERROR_UNKNOWN = 1000;

	public static final String EXTRA_DOWNLOAD_ID = "extra_download_id";
	public static final String EXTRA_NOTIFICATION_CLICK_DOWNLOAD_IDS = "extra_click_download_ids";
	public static final String INTENT_EXTRAS_SORT_BY_SIZE = "android.app.DownloadManager.extra_sortBySize";

	public static final int PAUSED_QUEUED_FOR_WIFI = 3;
	public static final int PAUSED_UNKNOWN = 4;
	public static final int PAUSED_WAITING_FOR_NETWORK = 2;
	public static final int PAUSED_WAITING_TO_RETRY = 1;

	public static final int STATUS_FAILED = 16;
	public static final int STATUS_PAUSED = 4;
	public static final int STATUS_PENDING = 1;
	public static final int STATUS_RUNNING = 2;
	public static final int STATUS_SUCCESSFUL = 8;

	private static final String[] QUERY_COLUMNS = {
		COLUMN_ID, COLUMN_TITLE, COLUMN_DESCRIPTION, COLUMN_URI,
		COLUMN_LOCAL_FILENAME, COLUMN_LOCAL_URI, COLUMN_MEDIAPROVIDER_URI,
		COLUMN_MEDIA_TYPE, COLUMN_TOTAL_SIZE_BYTES, COLUMN_BYTES_DOWNLOADED_SO_FAR,
		COLUMN_LAST_MODIFIED_TIMESTAMP, COLUMN_STATUS, COLUMN_REASON
	};

	/* No mobile-data cap is enforced by the broker, which is
	 * what a null return means on Android: no limit known. */
	public static Long getMaxBytesOverMobile(Context context) {
		return null;
	}

	public static Long getRecommendedMaxBytesOverMobile(Context context) {
		return null;
	}

	public static class Request {

		public static final int NETWORK_MOBILE = 1;
		public static final int NETWORK_WIFI = 2;

		public static final int VISIBILITY_HIDDEN = 2;
		public static final int VISIBILITY_VISIBLE = 0;
		public static final int VISIBILITY_VISIBLE_NOTIFY_COMPLETED = 1;
		public static final int VISIBILITY_VISIBLE_NOTIFY_ONLY_COMPLETION = 3;

		static final int DEST_DEFAULT = 0;
		static final int DEST_PUBLIC = 1;
		static final int DEST_EXTERNAL_FILES = 2;
		static final int DEST_URI = 3;

		final Uri uri;
		final List<String[]> headers = new ArrayList<String[]>();
		String title = "";
		String description = "";
		String mimeType = "";
		int allowedNetworkTypes = NETWORK_MOBILE | NETWORK_WIFI;
		boolean allowedOverMetered = true;
		boolean allowedOverRoaming = true;
		boolean requiresCharging = false;
		boolean requiresDeviceIdle = false;
		boolean showRunningNotification = true;
		boolean visibleInDownloadsUi = true;
		int notificationVisibility = VISIBILITY_VISIBLE_NOTIFY_COMPLETED;
		boolean allowScanningByMediaScanner = false;
		int destKind = DEST_DEFAULT;
		String destDirType = "";
		String destSubpath = "";

		public Request(Uri uri) {
			if (uri == null)
				throw new NullPointerException("Request uri must not be null");
			String scheme = uri.getScheme();
			if (!"http".equals(scheme) && !"https".equals(scheme))
				throw new IllegalArgumentException(
					"Can only use HTTP/HTTPS URIs, got: " + uri);
			this.uri = uri;
		}

		public Request addRequestHeader(String header, String value) {
			if (header == null || value == null)
				throw new NullPointerException("header and value must not be null");
			headers.add(new String[] {header, value});
			return this;
		}

		public void allowScanningByMediaScanner() {
			allowScanningByMediaScanner = true;
		}

		public Request setAllowedNetworkTypes(int allowedNetworkTypes) {
			this.allowedNetworkTypes = allowedNetworkTypes;
			return this;
		}

		public Request setAllowedOverMetered(boolean allowedOverMetered) {
			this.allowedOverMetered = allowedOverMetered;
			return this;
		}

		public Request setAllowedOverRoaming(boolean allowedOverRoaming) {
			this.allowedOverRoaming = allowedOverRoaming;
			return this;
		}

		public Request setDescription(CharSequence description) {
			this.description = description != null ? description.toString() : "";
			return this;
		}

		public Request setDestinationInExternalFilesDir(Context context, String dirType, String subPath) {
			destKind = DEST_EXTERNAL_FILES;
			destDirType = dirType != null ? dirType : "";
			destSubpath = subPath != null ? subPath : "";
			return this;
		}

		public Request setDestinationInExternalPublicDir(String dirType, String subPath) {
			destKind = DEST_PUBLIC;
			destDirType = dirType != null ? dirType : "";
			destSubpath = subPath != null ? subPath : "";
			return this;
		}

		public Request setDestinationUri(Uri uri) {
			if (uri == null || !"file".equals(uri.getScheme()))
				throw new IllegalArgumentException(
					"destination URI must be a file URI, got: " + uri);
			destKind = DEST_URI;
			destSubpath = uri.getPath();
			return this;
		}

		public Request setMimeType(String mimeType) {
			this.mimeType = mimeType != null ? mimeType : "";
			return this;
		}

		public Request setNotificationVisibility(int visibility) {
			this.notificationVisibility = visibility;
			return this;
		}

		public Request setRequiresCharging(boolean requiresCharging) {
			this.requiresCharging = requiresCharging;
			return this;
		}

		public Request setRequiresDeviceIdle(boolean requiresDeviceIdle) {
			this.requiresDeviceIdle = requiresDeviceIdle;
			return this;
		}

		public Request setShowRunningNotification(boolean showRunningNotification) {
			this.showRunningNotification = showRunningNotification;
			return this;
		}

		public Request setTitle(CharSequence title) {
			this.title = title != null ? title.toString() : "";
			return this;
		}

		public Request setVisibleInDownloadsUi(boolean visibleInDownloadsUi) {
			this.visibleInDownloadsUi = visibleInDownloadsUi;
			return this;
		}
	}

	public static class Query {

		long[] ids = null;
		int statusMask = 0;

		public Query setFilterById(long... ids) {
			this.ids = ids;
			return this;
		}

		public Query setFilterByStatus(int flags) {
			this.statusMask = flags;
			return this;
		}
	}

	public long enqueue(Request request) {
		if (!OncrocBridge.daemonMode()) {
			Slog.i("DownloadManager", "enqueue without oncrocd session; not transferred");
			return -1;
		}
		try {
			JSONObject req = new JSONObject();
			req.put("type", "enqueue_download");
			req.put("package", OncrocBridge.packageName());
			req.put("uri", request.uri.toString());
			req.put("title", request.title);
			req.put("description", request.description);
			req.put("mime_type", request.mimeType);
			switch (request.destKind) {
			case Request.DEST_PUBLIC:
				req.put("dest_kind", "public");
				break;
			case Request.DEST_EXTERNAL_FILES:
				req.put("dest_kind", "external_files");
				break;
			case Request.DEST_URI:
				req.put("dest_kind", "uri");
				break;
			default:
				req.put("dest_kind", "default");
				break;
			}
			req.put("dest_dir_type", request.destDirType);
			req.put("dest_subpath", request.destSubpath);
			JSONArray headers = new JSONArray();
			for (String[] pair : request.headers)
				headers.put(new JSONArray(pair));
			req.put("headers", headers);
			req.put("notification_visibility", request.notificationVisibility);
			req.put("visible_in_ui", request.visibleInDownloadsUi);
			JSONObject resp = OncrocBridge.callObject(req);
			if ("download_enqueued".equals(resp.optString("type"))) {
				long id = resp.optLong("id", -1);
				System.out.println("oncroc: download enqueued id=" + id);
				return id;
			}
			System.out.println("oncroc: enqueue failed: " + resp.optString("message", resp.optString("type", "error")));
			return -1;
		} catch (Exception e) {
			System.out.println("oncroc: enqueue failed: " + e);
			return -1;
		}
	}

	public Cursor query(Query query) {
		MatrixCursor cursor = new MatrixCursor(QUERY_COLUMNS);
		if (!OncrocBridge.daemonMode() || query == null)
			return cursor;
		try {
			JSONObject req = new JSONObject();
			req.put("type", "list_downloads");
			req.put("package", OncrocBridge.packageName());
			JSONArray ids = new JSONArray();
			if (query.ids != null) {
				for (long id : query.ids)
					ids.put(id);
			}
			req.put("ids", ids);
			req.put("status_mask", query.statusMask);
			JSONArray items = OncrocBridge.callObject(req).optJSONArray("items");
			if (items != null) {
				for (int i = 0; i < items.length(); i++) {
					JSONObject item = items.optJSONObject(i);
					if (item != null)
						cursor.addRow(downloadRow(item));
				}
			}
		} catch (Exception e) {
			System.out.println("oncroc: download query failed: " + e);
		}
		return cursor;
	}

	private Object[] downloadRow(JSONObject item) {
		String path = item.optString("local_path", "");
		String localUri = path.isEmpty() ? null : "file://" + path;
		return new Object[] {
			item.optLong("id", 0),
			item.optString("title", ""),
			item.optString("description", ""),
			item.optString("uri", ""),
			path.isEmpty() ? null : path,
			localUri,
			null,
			emptyToNull(item.optString("mime_type", "")),
			item.optLong("total_size", -1),
			item.optLong("bytes_so_far", 0),
			item.optLong("last_modified", 0),
			(long) item.optInt("status", STATUS_PENDING),
			(long) item.optInt("reason", 0)
		};
	}

	private static String emptyToNull(String value) {
		return value == null || value.isEmpty() ? null : value;
	}

	public int remove(long... ids) {
		if (!OncrocBridge.daemonMode() || ids == null || ids.length == 0)
			return 0;
		try {
			JSONObject req = new JSONObject();
			req.put("type", "remove_downloads");
			req.put("package", OncrocBridge.packageName());
			JSONArray arr = new JSONArray();
			for (long id : ids)
				arr.put(id);
			req.put("ids", arr);
			int count = (int) OncrocBridge.callObject(req).optLong("count", 0);
			System.out.println("oncroc: downloads removed count=" + count);
			return count;
		} catch (Exception e) {
			System.out.println("oncroc: remove failed: " + e);
			return 0;
		}
	}

	public Uri getUriForDownloadedFile(long id) {
		JSONObject item = findDownload(id);
		if (item == null || item.optInt("status", 0) != STATUS_SUCCESSFUL)
			return null;
		return Uri.parse("content://downloads/public_downloads/" + id);
	}

	public ParcelFileDescriptor openDownloadedFile(long id) throws FileNotFoundException {
		JSONObject item = findDownload(id);
		String path = item != null ? item.optString("local_path", "") : "";
		if (path.isEmpty())
			throw new FileNotFoundException("No download with id " + id);
		return ParcelFileDescriptor.open(new File(path), ParcelFileDescriptor.MODE_READ_ONLY);
	}

	public String getMimeTypeForDownloadedFile(long id) {
		JSONObject item = findDownload(id);
		return item != null ? emptyToNull(item.optString("mime_type", "")) : null;
	}

	public long addCompletedDownload(String title, String description, boolean scanningAllowed,
	                                 String mimeType, String localFilename, long fileSize,
	                                 boolean isMediaScanner) {
		return addCompletedDownload(title, description, scanningAllowed, mimeType,
			localFilename, fileSize, isMediaScanner, null, null);
	}

	public long addCompletedDownload(String title, String description, boolean scanningAllowed,
	                                 String mimeType, String localFilename, long fileSize,
	                                 boolean isMediaScanner, Uri contentUri, Uri mediaUri) {
		if (!OncrocBridge.daemonMode()) {
			Slog.i("DownloadManager", "addCompletedDownload without oncrocd session; not recorded");
			return -1;
		}
		try {
			JSONObject req = new JSONObject();
			req.put("type", "add_completed_download");
			req.put("package", OncrocBridge.packageName());
			req.put("title", title != null ? title : "");
			req.put("description", description != null ? description : "");
			req.put("path", localFilename != null ? localFilename : "");
			req.put("mime_type", mimeType != null ? mimeType : "");
			req.put("size", fileSize);
			JSONObject resp = OncrocBridge.callObject(req);
			if ("download_enqueued".equals(resp.optString("type")))
				return resp.optLong("id", -1);
			System.out.println("oncroc: addCompletedDownload failed: "
				+ resp.optString("message", resp.optString("type", "error")));
			return -1;
		} catch (Exception e) {
			System.out.println("oncroc: addCompletedDownload failed: " + e);
			return -1;
		}
	}

	private JSONObject findDownload(long id) {
		if (!OncrocBridge.daemonMode())
			return null;
		try {
			JSONObject req = new JSONObject();
			req.put("type", "list_downloads");
			req.put("package", OncrocBridge.packageName());
			JSONArray ids = new JSONArray();
			ids.put(id);
			req.put("ids", ids);
			req.put("status_mask", 0);
			JSONArray items = OncrocBridge.callObject(req).optJSONArray("items");
			if (items != null && items.length() > 0)
				return items.optJSONObject(0);
		} catch (Exception e) {
			System.out.println("oncroc: download lookup failed: " + e);
		}
		return null;
	}
}
