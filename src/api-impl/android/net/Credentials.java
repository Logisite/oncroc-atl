package android.net;

public class Credentials {

	private final int uid;
	private final int pid;
	private final int gid;

	public Credentials(int uid, int pid, int gid) {
		this.uid = uid;
		this.pid = pid;
		this.gid = gid;
	}

	public int getUid() {
		return uid;
	}

	public int getPid() {
		return pid;
	}

	public int getGid() {
		return gid;
	}
}
