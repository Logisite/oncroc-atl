package android.content;

import android.net.Uri;
import android.os.PatternMatcher;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/* Matching rules follow Android's intent filter semantics:
 * the action test passes when the intent action is listed
 * (or, with no intent action, when the filter declares at
 * least one action); every intent category must be present
 * in the filter; the type test honors wildcards in either
 * the filter or the intent type; and the data test walks
 * scheme, then authority, then path and scheme-specific
 * part, each only when the filter declares that part.
 * Filters declaring no data parts at all tolerate any data,
 * which is what makes plain action filters usable with
 * data-carrying intents. */
public class IntentFilter {

	public static final int MATCH_CATEGORY_MASK = 268369920;
	public static final int MATCH_ADJUSTMENT_MASK = 65535;
	public static final int MATCH_ADJUSTMENT_NORMAL = 32768;

	public static final int MATCH_CATEGORY_EMPTY = 1048576;
	public static final int MATCH_CATEGORY_SCHEME = 2097152;
	public static final int MATCH_CATEGORY_HOST = 3145728;
	public static final int MATCH_CATEGORY_PORT = 4194304;
	public static final int MATCH_CATEGORY_PATH = 5242880;
	public static final int MATCH_CATEGORY_SCHEME_SPECIFIC_PART = 5767168;
	public static final int MATCH_CATEGORY_TYPE = 6291456;

	public static final int NO_MATCH_TYPE = -1;
	public static final int NO_MATCH_DATA = -2;
	public static final int NO_MATCH_ACTION = -3;
	public static final int NO_MATCH_CATEGORY = -4;

	public static final int SYSTEM_HIGH_PRIORITY = 1000;
	public static final int SYSTEM_LOW_PRIORITY = -1000;

	public static final class AuthorityEntry {
		private final String host;
		private final int port;

		public AuthorityEntry(String host, String port) {
			this.host = host;
			this.port = parsePort(port);
		}

		private static int parsePort(String port) {
			if (port == null || port.isEmpty())
				return -1;
			try {
				return Integer.parseInt(port);
			} catch (NumberFormatException e) {
				return -1;
			}
		}

		public String getHost() {
			return host;
		}

		public int getPort() {
			return port;
		}

		public int match(Uri uri) {
			if (uri == null)
				return NO_MATCH_DATA;
			if (port >= 0 && port != uri.getPort())
				return NO_MATCH_DATA;
			int result = MATCH_CATEGORY_HOST;
			if (port >= 0)
				result |= MATCH_CATEGORY_PORT;
			if (host == null)
				return result;
			String uriHost = uri.getHost();
			if (uriHost == null)
				return NO_MATCH_DATA;
			if (host.startsWith("*.")) {
				String suffix = host.substring(1);
				if (uriHost.length() <= suffix.length()
						|| !uriHost.toLowerCase().endsWith(suffix.toLowerCase()))
					return NO_MATCH_DATA;
				return result;
			}
			return host.equalsIgnoreCase(uriHost) ? result : NO_MATCH_DATA;
		}

		@Override
		public boolean equals(Object other) {
			if (!(other instanceof AuthorityEntry))
				return false;
			AuthorityEntry that = (AuthorityEntry)other;
			return port == that.port
				&& (host == null ? that.host == null : host.equals(that.host));
		}

		@Override
		public int hashCode() {
			return (host != null ? host.hashCode() : 0) + port;
		}
	}

	private final List<String> actions = new ArrayList<String>();
	private final List<String> categories = new ArrayList<String>();
	private final List<String> dataTypes = new ArrayList<String>();
	private final List<String> dataSchemes = new ArrayList<String>();
	private final List<AuthorityEntry> dataAuthorities = new ArrayList<AuthorityEntry>();
	private final List<PatternMatcher> dataPaths = new ArrayList<PatternMatcher>();
	private final List<PatternMatcher> dataSchemeSpecificParts = new ArrayList<PatternMatcher>();
	private int priority;

	public IntentFilter() {}

	public IntentFilter(String action) {
		addAction(action);
	}

	public IntentFilter(String action, String category) {
		addAction(action);
		addCategory(category);
	}

	public IntentFilter(IntentFilter other) {
		actions.addAll(other.actions);
		categories.addAll(other.categories);
		dataTypes.addAll(other.dataTypes);
		dataSchemes.addAll(other.dataSchemes);
		dataAuthorities.addAll(other.dataAuthorities);
		dataPaths.addAll(other.dataPaths);
		dataSchemeSpecificParts.addAll(other.dataSchemeSpecificParts);
		priority = other.priority;
	}

	public static IntentFilter create(String action, String category) {
		return new IntentFilter(action, category);
	}

	private static void addUnique(List<String> list, String value) {
		if (value != null && !list.contains(value))
			list.add(value);
	}

	public final void addAction(String action) {
		addUnique(actions, action);
	}

	public final int countActions() {
		return actions.size();
	}

	public final boolean hasAction(String action) {
		return actions.contains(action);
	}

	public final boolean matchAction(String action) {
		return hasAction(action);
	}

	public final String getAction(int index) {
		return actions.get(index);
	}

	public final Iterator<String> actionsIterator() {
		return actions.iterator();
	}

	public final void addCategory(String category) {
		addUnique(categories, category);
	}

	public final int countCategories() {
		return categories.size();
	}

	public final boolean hasCategory(String category) {
		return categories.contains(category);
	}

	public final String getCategory(int index) {
		return categories.get(index);
	}

	public final Iterator<String> categoriesIterator() {
		return categories.iterator();
	}

	// Returns the first intent category missing from this
	// filter, or null when every category matched.
	public final String matchCategories(Set<String> intentCategories) {
		if (intentCategories == null)
			return null;
		for (String category : intentCategories) {
			if (!hasCategory(category))
				return category;
		}
		return null;
	}

	public final void addDataType(String type) {
		addUnique(dataTypes, type);
	}

	public final int countDataTypes() {
		return dataTypes.size();
	}

	public final boolean hasDataType(String type) {
		return type != null && matchType(type);
	}

	public final String getDataType(int index) {
		return dataTypes.get(index);
	}

	public final Iterator<String> typesIterator() {
		return dataTypes.iterator();
	}

	public final void addDataScheme(String dataScheme) {
		addUnique(dataSchemes, dataScheme);
	}

	public final int countDataSchemes() {
		return dataSchemes.size();
	}

	public final boolean hasDataScheme(String dataScheme) {
		if (dataScheme == null)
			return false;
		for (String scheme : dataSchemes) {
			if (scheme.equalsIgnoreCase(dataScheme))
				return true;
		}
		return false;
	}

	public final String getDataScheme(int index) {
		return dataSchemes.get(index);
	}

	public final Iterator<String> schemesIterator() {
		return dataSchemes.iterator();
	}

	public final void addDataAuthority(String host, String port) {
		AuthorityEntry entry = new AuthorityEntry(host, port);
		if (!dataAuthorities.contains(entry))
			dataAuthorities.add(entry);
	}

	public final int countDataAuthorities() {
		return dataAuthorities.size();
	}

	public final AuthorityEntry getDataAuthority(int index) {
		return dataAuthorities.get(index);
	}

	public final boolean hasDataAuthority(Uri data) {
		return data != null && matchDataAuthority(data) >= 0;
	}

	public final int matchDataAuthority(Uri data) {
		if (data == null)
			return NO_MATCH_DATA;
		for (AuthorityEntry entry : dataAuthorities) {
			int entryMatch = entry.match(data);
			if (entryMatch >= 0)
				return entryMatch;
		}
		return NO_MATCH_DATA;
	}

	public final Iterator<AuthorityEntry> authoritiesIterator() {
		return dataAuthorities.iterator();
	}

	public final void addDataPath(String path, int type) {
		if (path != null)
			dataPaths.add(new PatternMatcher(path, type));
	}

	public final int countDataPaths() {
		return dataPaths.size();
	}

	public final PatternMatcher getDataPath(int index) {
		return dataPaths.get(index);
	}

	public final boolean hasDataPath(String path) {
		return path != null && matchAny(dataPaths, path);
	}

	public final Iterator<PatternMatcher> pathsIterator() {
		return dataPaths.iterator();
	}

	public final void addDataSchemeSpecificPart(String ssp, int type) {
		if (ssp != null)
			dataSchemeSpecificParts.add(new PatternMatcher(ssp, type));
	}

	public final int countDataSchemeSpecificParts() {
		return dataSchemeSpecificParts.size();
	}

	public final PatternMatcher getDataSchemeSpecificPart(int index) {
		return dataSchemeSpecificParts.get(index);
	}

	public final boolean hasDataSchemeSpecificPart(String ssp) {
		return ssp != null && matchAny(dataSchemeSpecificParts, ssp);
	}

	public final Iterator<PatternMatcher> schemeSpecificPartsIterator() {
		return dataSchemeSpecificParts.iterator();
	}

	private static boolean matchAny(List<PatternMatcher> matchers, String value) {
		for (PatternMatcher matcher : matchers) {
			if (matcher.match(value))
				return true;
		}
		return false;
	}

	public final void setPriority(int priority) {
		if (priority > SYSTEM_HIGH_PRIORITY)
			priority = SYSTEM_HIGH_PRIORITY;
		else if (priority < SYSTEM_LOW_PRIORITY)
			priority = SYSTEM_LOW_PRIORITY;
		this.priority = priority;
	}

	public final int getPriority() {
		return priority;
	}

	public final int describeContents() {
		return 0;
	}

	private boolean matchType(String type) {
		for (String filterType : dataTypes) {
			if (mimeMatches(filterType, type))
				return true;
		}
		return false;
	}

	// Wildcard-aware MIME comparison: a star in either the
	// top-level or subtype position on either side matches
	// anything in that position.
	private static boolean mimeMatches(String filterType, String type) {
		if (filterType.equals(type))
			return true;
		int filterSlash = filterType.indexOf('/');
		int typeSlash = type.indexOf('/');
		if (filterSlash < 0 || typeSlash < 0)
			return false;
		String filterTop = filterType.substring(0, filterSlash);
		String filterSub = filterType.substring(filterSlash + 1);
		String typeTop = type.substring(0, typeSlash);
		String typeSub = type.substring(typeSlash + 1);
		boolean topMatches = filterTop.equals("*") || typeTop.equals("*")
			|| filterTop.equalsIgnoreCase(typeTop);
		boolean subMatches = filterSub.equals("*") || typeSub.equals("*")
			|| filterSub.equalsIgnoreCase(typeSub);
		return topMatches && subMatches;
	}

	public final int matchData(String type, String scheme, Uri data) {
		int match = MATCH_ADJUSTMENT_NORMAL;
		boolean hasType = countDataTypes() > 0;
		boolean hasScheme = countDataSchemes() > 0;
		boolean hasAuthority = countDataAuthorities() > 0;
		boolean hasPath = countDataPaths() > 0;
		boolean hasSsp = countDataSchemeSpecificParts() > 0;
		boolean hasDataSpec = hasScheme || hasAuthority || hasPath || hasSsp;

		if (type != null) {
			if (matchType(type)) {
				match |= MATCH_CATEGORY_TYPE;
			} else if (hasType) {
				return NO_MATCH_TYPE;
			}
			// With no declared types, the declared data
			// parts (or their absence) govern instead:
			// scheme-only filters ignore the intent type,
			// and action-only filters tolerate any data.
		}
		if (data != null) {
			if (scheme != null) {
				if (!hasDataScheme(scheme)) {
					if (hasDataSpec)
						return NO_MATCH_DATA;
				} else {
					match |= MATCH_CATEGORY_SCHEME;
					if (hasAuthority) {
						int authorityMatch = matchDataAuthority(data);
						if (authorityMatch < 0)
							return NO_MATCH_DATA;
						match |= authorityMatch & MATCH_CATEGORY_MASK;
					}
					if (hasPath) {
						if (!hasDataPath(data.getPath()))
							return NO_MATCH_DATA;
						match |= MATCH_CATEGORY_PATH;
					}
					if (hasSsp) {
						if (!hasDataSchemeSpecificPart(data.getSchemeSpecificPart()))
							return NO_MATCH_DATA;
						match |= MATCH_CATEGORY_SCHEME_SPECIFIC_PART;
					}
				}
			} else if (hasDataSpec) {
				return NO_MATCH_DATA;
			}
		} else {
			if (hasDataSpec)
				return NO_MATCH_DATA;
			if (type == null && hasType)
				return NO_MATCH_TYPE;
		}
		return match;
	}

	public final int match(String action, String type, String scheme, Uri data,
	                         Set<String> categories, String logTag) {
		if (action == null) {
			if (countActions() == 0)
				return NO_MATCH_ACTION;
		} else if (!hasAction(action)) {
			return NO_MATCH_ACTION;
		}
		if (matchCategories(categories) != null)
			return NO_MATCH_CATEGORY;
		int dataMatch = matchData(type, scheme, data);
		if (dataMatch < 0)
			return dataMatch;
		return (dataMatch & MATCH_CATEGORY_MASK) | MATCH_ADJUSTMENT_NORMAL;
	}

	public final int match(ContentResolver resolver, Intent intent, boolean defaultValues, String logTag) {
		if (intent == null)
			return NO_MATCH_ACTION;
		String type = intent.getType();
		Uri data = intent.getData();
		if (type == null && data != null && resolver != null) {
			try {
				type = resolver.getType(data);
			} catch (Exception ignored) {
				type = null;
			}
		}
		return match(intent.getAction(), type, intent.getScheme(), data,
			intent.getCategories(), logTag);
	}

	public Predicate<Intent> asPredicate() {
		return new Predicate<Intent>() {
			public boolean test(Intent intent) {
				return match(intent.getAction(), intent.getType(), intent.getScheme(),
					intent.getData(), intent.getCategories(), null) >= 0;
			}
		};
	}

	public Predicate<Intent> asPredicateWithTypeResolution(final ContentResolver resolver) {
		return new Predicate<Intent>() {
			public boolean test(Intent intent) {
				return match(resolver, intent, false, null) >= 0;
			}
		};
	}
}
