package android.hardware.camera2;

/* Why a capture request failed. */
public final class CaptureFailure {

	public static final int TEMPLATE = 0;
	public static final int ERROR = 1;

	private final CaptureRequest request;
	private final int reason;
	private final long frameNumber;
	private final int sequenceId;

	public CaptureFailure(CaptureRequest request, int reason, long frameNumber, int sequenceId) {
		this.request = request;
		this.reason = reason;
		this.frameNumber = frameNumber;
		this.sequenceId = sequenceId;
	}

	public CaptureRequest getRequest() {
		return request;
	}

	public int getReason() {
		return reason;
	}

	public long getFrameNumber() {
		return frameNumber;
	}

	public int getSequenceId() {
		return sequenceId;
	}
}
