package android.app;

import android.media.AudioAttributes;
import android.net.Uri;
import java.util.Arrays;
import java.util.Objects;

public class NotificationChannel {

	private final String id;
	private final CharSequence name;
	private final int importance;
	private String description;
	private String group;
	private Uri sound;
	private AudioAttributes audioAttributes;
	private boolean soundUserSet;
	private long[] vibrationPattern;
	private boolean vibrateEnabled;
	private int lightColor;
	private boolean lightsEnabled;
	private int lockscreenVisibility;
	private boolean showBadge = true;
	private boolean bypassDnd;
	private boolean bubbleEnabled;

	public NotificationChannel(String id, CharSequence name, int importance) {
		this.id = id;
		this.name = name;
		this.importance = importance;
	}

	public String getId() {
		return id;
	}

	public CharSequence getName() {
		return name;
	}

	public int getImportance() {
		return importance;
	}

	public int getOriginalImportance() {
		return importance;
	}

	public boolean hasUserSetImportance() {
		return false;
	}

	public boolean hasUserSetSound() {
		return soundUserSet;
	}

	public String getDescription() {
		return description;
	}

	public String getGroup() {
		return group;
	}

	public String getParentChannelId() {
		return null;
	}

	public String getConversationId() {
		return null;
	}

	public boolean isConversation() {
		return false;
	}

	public boolean isDemoted() {
		return false;
	}

	public boolean isImportantConversation() {
		return false;
	}

	public boolean isBlockable() {
		return true;
	}

	public boolean canBubble() {
		return bubbleEnabled && importance == NotificationManager.IMPORTANCE_HIGH;
	}

	public boolean canBypassDnd() {
		return bypassDnd;
	}

	public boolean canShowBadge() {
		return showBadge && importance >= NotificationManager.IMPORTANCE_LOW;
	}

	public AudioAttributes getAudioAttributes() {
		return audioAttributes;
	}

	public long[] getVibrationPattern() {
		return vibrationPattern != null ? vibrationPattern.clone() : null;
	}

	public int getLockscreenVisibility() {
		return lockscreenVisibility;
	}

	public void setLockscreenVisibility(int a) {
		this.lockscreenVisibility = a;
	}

	public void setShowBadge(boolean a) {
		this.showBadge = a;
	}

	public void setGroup(String grp) {
		this.group = grp;
	}

	public void setBubble(boolean bubble) {
		this.bubbleEnabled = bubble;
	}

	public void enableLights(boolean en) {
		this.lightsEnabled = en;
	}

	public boolean shouldShowLights() {
		return lightsEnabled;
	}

	public void setLightColor(int color) {
		this.lightColor = color;
	}

	public int getLightColor() {
		return lightColor;
	}

	public void setVibrationPattern(long[] pattern) {
		this.vibrationPattern = pattern != null ? pattern.clone() : null;
	}

	public void enableVibration(boolean en) {
		this.vibrateEnabled = en;
	}

	public boolean shouldVibrate() {
		return vibrateEnabled || vibrationPattern != null;
	}

	public void setSound(Uri uri, AudioAttributes attrs) {
		this.sound = uri;
		this.audioAttributes = attrs;
		this.soundUserSet = true;
	}

	public Uri getSound() {
		return sound;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public void setBypassDnd(boolean bypassDnd) {
		this.bypassDnd = bypassDnd;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o)
			return true;
		if (!(o instanceof NotificationChannel))
			return false;
		NotificationChannel other = (NotificationChannel) o;
		return importance == other.importance
			&& lightColor == other.lightColor
			&& lightsEnabled == other.lightsEnabled
			&& vibrateEnabled == other.vibrateEnabled
			&& Objects.equals(id, other.id)
			&& Objects.equals(name, other.name)
			&& Objects.equals(sound, other.sound)
			&& Objects.equals(audioAttributes, other.audioAttributes)
			&& Arrays.equals(vibrationPattern, other.vibrationPattern);
	}

	@Override
	public int hashCode() {
		int result = Objects.hash(id, name, importance, sound, audioAttributes,
			lightColor, lightsEnabled, vibrateEnabled);
		result = 31 * result + Arrays.hashCode(vibrationPattern);
		return result;
	}

	@Override
	public String toString() {
		return "NotificationChannel{id='" + id + "', name=" + name
			+ ", importance=" + importance + "}";
	}
}
