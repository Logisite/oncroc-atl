package android.app;

import java.util.List;

public class NotificationChannelGroup {

	private final String id;
	private final CharSequence name;
	private String description;

	public NotificationChannelGroup(String id, CharSequence name) {
		this.id = id;
		this.name = name;
	}

	public String getId() {
		return id;
	}

	public CharSequence getName() {
		return name;
	}

	public String getDescription() {
		return description;
	}

	public List<NotificationChannel> getChannels() {
		return NotificationManager.channelsInGroup(id);
	}

	public void setDescription(String description) {
		this.description = description;
	}
}
