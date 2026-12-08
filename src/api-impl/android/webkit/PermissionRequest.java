package android.webkit;

/* A resource permission request from the page (camera,
 * microphone). The framework side that raises these is
 * not wired yet; the type exists so clients overriding
 * WebChromeClient.onPermissionRequest compile and link
 * against the real SDK shape. */
public abstract class PermissionRequest {

	public static final String RESOURCE_VIDEO_CAPTURE = "android.webkit.resource.VIDEO_CAPTURE";
	public static final String RESOURCE_AUDIO_CAPTURE = "android.webkit.resource.AUDIO_CAPTURE";
	public static final String RESOURCE_PROTECTED_MEDIA_ID = "android.webkit.resource.PROTECTED_MEDIA_ID";
	public static final String RESOURCE_MIDI_SYSEX = "android.webkit.resource.MIDI_SYSEX";

	public abstract String getOrigin();

	public abstract String[] getResources();

	public abstract void grant(String[] resources);

	public abstract void deny();
}
