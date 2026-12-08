package android.hardware.camera2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

/* Configuration for a capture session: output streams,
 * session type, executor, and state callback. */
public final class SessionConfiguration {

	public static final int SESSION_REGULAR = 0;
	public static final int SESSION_HIGH_SPEED = 1;
	public static final int SESSION_STREAM_USE_CASE = 2;

	private final int sessionType;
	private final List<OutputConfiguration> outputs;
	private final Executor executor;
	private final CameraCaptureSession.StateCallback stateCallback;

	public SessionConfiguration(int sessionType, List<OutputConfiguration> outputs,
	                            Executor executor,
	                            CameraCaptureSession.StateCallback stateCallback) {
		this.sessionType = sessionType;
		this.outputs = outputs != null
			? Collections.unmodifiableList(new ArrayList<OutputConfiguration>(outputs))
			: Collections.<OutputConfiguration>emptyList();
		this.executor = executor;
		this.stateCallback = stateCallback;
	}

	public int getSessionType() {
		return sessionType;
	}

	public List<OutputConfiguration> getOutputConfigurations() {
		return outputs;
	}

	public Executor getExecutor() {
		return executor;
	}

	public CameraCaptureSession.StateCallback getStateCallback() {
		return stateCallback;
	}
}
