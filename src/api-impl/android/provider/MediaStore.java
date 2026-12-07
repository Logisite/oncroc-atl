package android.provider;

import android.content.ContentResolver;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.IOException;

public class MediaStore {

	public static final String AUTHORITY = "media";

	public interface MediaColumns {

		public static final String ALBUM = "album";
		public static final String ALBUM_ARTIST = "album_artist";
		public static final String ARTIST = "artist";
		public static final String AUTHOR = "author";
		public static final String BITRATE = "bitrate";
		public static final String BUCKET_DISPLAY_NAME = "bucket_display_name";
		public static final String BUCKET_ID = "bucket_id";
		public static final String CAPTURE_FRAMERATE = "capture_framerate";
		public static final String CD_TRACK_NUMBER = "cd_track_number";
		public static final String COMPILATION = "compilation";
		public static final String COMPOSER = "composer";
		public static final String DATA = "_data";
		public static final String DATE_ADDED = "date_added";
		public static final String DATE_EXPIRES = "date_expires";
		public static final String DATE_MODIFIED = "date_modified";
		public static final String DATE_TAKEN = "datetaken";
		public static final String DISC_NUMBER = "disc_number";
		public static final String DISPLAY_NAME = "_display_name";
		public static final String DOCUMENT_ID = "document_id";
		public static final String DURATION = "duration";
		public static final String GENERATION_ADDED = "generation_added";
		public static final String GENERATION_MODIFIED = "generation_modified";
		public static final String GENRE = "genre";
		public static final String HEIGHT = "height";
		public static final String INFERRED_DATE = "inferred_date";
		public static final String INSTANCE_ID = "instance_id";
		public static final String IS_DOWNLOAD = "is_download";
		public static final String IS_DRM = "is_drm";
		public static final String IS_FAVORITE = "is_favorite";
		public static final String IS_PENDING = "is_pending";
		public static final String IS_TRASHED = "is_trashed";
		public static final String MIME_TYPE = "mime_type";
		public static final String NUM_TRACKS = "num_tracks";
		public static final String OEM_METADATA = "oem_metadata";
		public static final String ORIENTATION = "orientation";
		public static final String ORIGINAL_DOCUMENT_ID = "original_document_id";
		public static final String OWNER_PACKAGE_NAME = "owner_package_name";
		public static final String RELATIVE_PATH = "relative_path";
		public static final String RESOLUTION = "resolution";
		public static final String SIZE = "_size";
		public static final String TITLE = "title";
		public static final String VOLUME_NAME = "volume_name";
		public static final String WIDTH = "width";
		public static final String WRITER = "writer";
		public static final String XMP = "xmp";
		public static final String YEAR = "year";
	}


	public static class Images {

		public static class Media implements MediaColumns {

			public static final Uri EXTERNAL_CONTENT_URI = Uri.parse("content://media/external/images/media");
			public static final Uri INTERNAL_CONTENT_URI = Uri.parse("content://media/internal/images/media");
		
			public static Uri getContentUri(String volumeName) {
				return Uri.parse("content://media/" + volumeName + "/images/media");
			}

			public static Cursor query(ContentResolver resolver, Uri uri, String[] projection) {
				return resolver.query(uri, projection, null, null, null);
			}

			public static Cursor query(ContentResolver resolver, Uri uri, String[] projection,
					String selection) {
				return resolver.query(uri, projection, selection, null, null);
			}

			public static Cursor query(ContentResolver resolver, Uri uri, String[] projection,
					String selection, String[] selectionArgs, String sortOrder) {
				return resolver.query(uri, projection, selection, selectionArgs, sortOrder);
			}

			public static Bitmap getBitmap(ContentResolver resolver, Uri uri) throws IOException {
				ParcelFileDescriptor fd = resolver.openFileDescriptor(uri, "r");
				try {
					return BitmapFactory.decodeFileDescriptor(fd.getFileDescriptor(), null, null);
				} finally {
					fd.close();
				}
			}
}

		public static class Thumbnails {

			public static final Uri EXTERNAL_CONTENT_URI = Uri.parse("content://media/external/images/media");

			public static Cursor queryMiniThumbnail(ContentResolver contentResolver, long id, int kind, String[] projection) {
				return null;
			}

			public static Bitmap getThumbnail(ContentResolver contentResolver, long imageId, long groupId, int kind, BitmapFactory.Options options) throws IOException {
				Uri uri = Media.EXTERNAL_CONTENT_URI.buildUpon().appendPath(String.valueOf(imageId)).build();
				try (ParcelFileDescriptor fd = contentResolver.openFileDescriptor(uri, "r")) {
					return BitmapFactory.decodeFileDescriptor(fd.getFileDescriptor(), null, options);
				}
			}
		}
	}

	public static class Video {

		public static class Media implements MediaColumns {

			public static final Uri EXTERNAL_CONTENT_URI = Uri.parse("content://media/external/video/media");
			public static final Uri INTERNAL_CONTENT_URI = Uri.parse("content://media/internal/video/media");
		
			public static Cursor query(ContentResolver resolver, Uri uri, String[] projection) {
				return resolver.query(uri, projection, null, null, null);
			}

			public static Cursor query(ContentResolver resolver, Uri uri, String[] projection,
					String selection) {
				return resolver.query(uri, projection, selection, null, null);
			}

			public static Cursor query(ContentResolver resolver, Uri uri, String[] projection,
					String selection, String[] selectionArgs, String sortOrder) {
				return resolver.query(uri, projection, selection, selectionArgs, sortOrder);
			}
}

		public static class Thumbnails {

			public static final Uri EXTERNAL_CONTENT_URI = Uri.parse("content://media/external/video/media");

			public static Bitmap getThumbnail(ContentResolver contentResolver, long videoId, int kind, BitmapFactory.Options options) throws IOException {
				Uri uri = Media.EXTERNAL_CONTENT_URI.buildUpon().appendPath(String.valueOf(videoId)).build();
				try (ParcelFileDescriptor fd = contentResolver.openFileDescriptor(uri, "r")) {
					return BitmapFactory.decodeFileDescriptor(fd.getFileDescriptor(), null, options);
				}
			}
		}
	}

	public static class Audio {

		public static class Media implements MediaColumns {

			public static final Uri EXTERNAL_CONTENT_URI = Uri.parse("content://media/external/audio/media");
		
			public static Cursor query(ContentResolver resolver, Uri uri, String[] projection) {
				return resolver.query(uri, projection, null, null, null);
			}

			public static Cursor query(ContentResolver resolver, Uri uri, String[] projection,
					String selection) {
				return resolver.query(uri, projection, selection, null, null);
			}

			public static Cursor query(ContentResolver resolver, Uri uri, String[] projection,
					String selection, String[] selectionArgs, String sortOrder) {
				return resolver.query(uri, projection, selection, selectionArgs, sortOrder);
			}
}

		public static class Artists {
			public static final Uri EXTERNAL_CONTENT_URI = Uri.parse("content://media/external/audio/artists");
		}

		public static class Albums {
			public static final Uri EXTERNAL_CONTENT_URI = Uri.parse("content://media/external/audio/albums");
		}

		public static class Genres {
			public static final Uri EXTERNAL_CONTENT_URI = Uri.parse("content://media/external/audio/genres");
		}
	}

	public static class Files {

		public interface FileColumns {

			public static final String MEDIA_TYPE = "media_type";
			public static final int MEDIA_TYPE_AUDIO = 2;
			public static final int MEDIA_TYPE_DOCUMENT = 6;
			public static final int MEDIA_TYPE_IMAGE = 1;
			public static final int MEDIA_TYPE_NONE = 0;
			public static final int MEDIA_TYPE_PLAYLIST = 4;
			public static final int MEDIA_TYPE_SUBTITLE = 5;
			public static final int MEDIA_TYPE_VIDEO = 3;
			public static final String MIME_TYPE = "mime_type";
			public static final String PARENT = "parent";
		}



		public static Uri getContentUri(String type) {
			return Uri.parse("content://media/files/" + type);
		}
	}
}
