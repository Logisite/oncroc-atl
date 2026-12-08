package android.hardware.camera2;

/* Result of a completed capture. Only frame/sequence
 * identity is modelled until the capture pipeline chunk
 * produces real per-frame results. */
public final class TotalCaptureResult {

	private final long frameNumber;
	private final int sequenceId;

	public TotalCaptureResult(long frameNumber, int sequenceId) {
		this.frameNumber = frameNumber;
		this.sequenceId = sequenceId;
	}

	public long getFrameNumber() {
		return frameNumber;
	}

	public int getSequenceId() {
		return sequenceId;
	}
}
