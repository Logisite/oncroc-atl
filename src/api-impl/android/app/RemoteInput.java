package android.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.Parcelable;
import java.util.HashSet;
import java.util.Set;

public class RemoteInput implements Parcelable {

	public static final int EDIT_CHOICES_BEFORE_SENDING_AUTO = 0;
	public static final int EDIT_CHOICES_BEFORE_SENDING_DISABLED = 1;
	public static final int EDIT_CHOICES_BEFORE_SENDING_ENABLED = 2;

	private static final String EXTRA_RESULTS = "android.remoteinput.results";

	private final String resultKey;
	private CharSequence label;
	private CharSequence[] choices;
	private boolean allowFreeFormInput = true;
	private Bundle extras;
	private boolean dataOnlyResult;
	private int editChoicesBeforeSending = EDIT_CHOICES_BEFORE_SENDING_AUTO;
	private Set<String> allowedDataTypes = new HashSet<String>();

	private RemoteInput(Builder builder) {
		this.resultKey = builder.resultKey;
		this.label = builder.label;
		this.choices = builder.choices != null ? builder.choices.clone() : null;
		this.allowFreeFormInput = builder.allowFreeFormInput;
		this.extras = builder.extras;
		this.dataOnlyResult = builder.dataOnlyResult;
		this.editChoicesBeforeSending = builder.editChoicesBeforeSending;
		this.allowedDataTypes = new HashSet<String>(builder.allowedDataTypes);
	}

	public String getResultKey() {
		return resultKey;
	}

	public CharSequence getLabel() {
		return label;
	}

	public CharSequence[] getChoices() {
		return choices != null ? choices.clone() : null;
	}

	public boolean getAllowFreeFormInput() {
		return allowFreeFormInput;
	}

	public Bundle getExtras() {
		return extras;
	}

	public boolean isDataOnlyResult() {
		return dataOnlyResult;
	}

	public int getEditChoicesBeforeSending() {
		return editChoicesBeforeSending;
	}

	public Set<String> getAllowedDataTypes() {
		return new HashSet<String>(allowedDataTypes);
	}

	public int describeContents() {
		return 0;
	}

	public static Bundle getResultsFromIntent(Intent intent) {
		if (intent == null)
			return null;
		Bundle extras = intent.getExtras();
		if (extras == null)
			return null;
		return extras.getBundle(EXTRA_RESULTS);
	}

	public static final class Builder {

		private final String resultKey;
		private CharSequence label;
		private CharSequence[] choices;
		private boolean allowFreeFormInput = true;
		private Bundle extras;
		private boolean dataOnlyResult;
		private int editChoicesBeforeSending = EDIT_CHOICES_BEFORE_SENDING_AUTO;
		private Set<String> allowedDataTypes = new HashSet<String>();

		public Builder(String resultKey) {
			this.resultKey = resultKey;
		}

		public Builder setLabel(CharSequence label) {
			this.label = label;
			return this;
		}

		public Builder setChoices(CharSequence[] choices) {
			this.choices = choices != null ? choices.clone() : null;
			return this;
		}

		public Builder setAllowFreeFormInput(boolean allowFreeFormInput) {
			this.allowFreeFormInput = allowFreeFormInput;
			return this;
		}

		public Builder addExtras(Bundle extras) {
			if (extras != null) {
				if (this.extras == null)
					this.extras = new Bundle();
				this.extras.putAll(extras);
			}
			return this;
		}

		public Builder setDataOnlyResult(boolean dataOnlyResult) {
			this.dataOnlyResult = dataOnlyResult;
			return this;
		}

		public Builder setEditChoicesBeforeSending(int editChoicesBeforeSending) {
			this.editChoicesBeforeSending = editChoicesBeforeSending;
			return this;
		}

		public Builder setAllowedDataTypes(Set<String> allowedDataTypes) {
			this.allowedDataTypes = allowedDataTypes != null
				? new HashSet<String>(allowedDataTypes) : new HashSet<String>();
			return this;
		}

		public RemoteInput build() {
			return new RemoteInput(this);
		}
	}
}
