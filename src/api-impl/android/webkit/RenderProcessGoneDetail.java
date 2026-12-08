package android.webkit;

/* Detail for WebViewClient.onRenderProcessGone. WebKitGTK
 * runs web content in its own process already; this type
 * exists at its SDK shape for the callback signature. */
public abstract class RenderProcessGoneDetail {

	public abstract boolean didCrash();

	public abstract int rendererPriorityAtExit();
}
