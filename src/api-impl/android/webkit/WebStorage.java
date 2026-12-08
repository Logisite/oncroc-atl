package android.webkit;

public class WebStorage {

	public interface QuotaUpdater {
		void updateQuota(long newQuota);
	}

	private static final WebStorage INSTANCE = new WebStorage();

	public static WebStorage getInstance() {
		return INSTANCE;
	}

	public void deleteAllData() {}
}
