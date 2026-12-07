package android.app;

import android.content.ComponentName;
import android.service.notification.Condition;

public class AutomaticZenRule {

	private String id;
	private String name;
	private int interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL;
	private Condition triggeringCondition;
	private String conditionId;
	private final ComponentName component;
	private final long creationTime;
	private boolean enabled = true;
	private int type;

	public AutomaticZenRule(String name, Condition triggeringCondition,
			ComponentName component, int interruptionFilter) {
		this.name = name;
		this.triggeringCondition = triggeringCondition;
		this.component = component;
		this.interruptionFilter = interruptionFilter;
		this.conditionId = triggeringCondition != null
			? String.valueOf(triggeringCondition.getId()) : null;
		this.creationTime = System.currentTimeMillis();
	}

	public AutomaticZenRule(AutomaticZenRule other) {
		this.id = other.id;
		this.name = other.name;
		this.interruptionFilter = other.interruptionFilter;
		this.triggeringCondition = other.triggeringCondition;
		this.conditionId = other.conditionId;
		this.component = other.component;
		this.creationTime = other.creationTime;
		this.enabled = other.enabled;
		this.type = other.type;
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public int getInterruptionFilter() {
		return interruptionFilter;
	}

	public void setInterruptionFilter(int interruptionFilter) {
		this.interruptionFilter = interruptionFilter;
	}

	public Condition getTriggeringCondition() {
		return triggeringCondition;
	}

	public void setTriggeringCondition(Condition triggeringCondition) {
		this.triggeringCondition = triggeringCondition;
		this.conditionId = triggeringCondition != null
			? String.valueOf(triggeringCondition.getId()) : null;
	}

	public String getConditionId() {
		return conditionId;
	}

	public long getCreationTime() {
		return creationTime;
	}

	public ComponentName getComponent() {
		return component;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public int getType() {
		return type;
	}

	public void setType(int type) {
		this.type = type;
	}
}
