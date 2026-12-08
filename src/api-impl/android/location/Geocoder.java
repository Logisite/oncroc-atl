package android.location;

import android.content.Context;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/* Reverse/forward geocoding via the OpenStreetMap
 * Nominatim service, the network backend available to
 * desktop ATL. Offline or HTTP failures surface as
 * IOException, like AOSP's backend-unavailable path. */
public class Geocoder {

	private static final String USER_AGENT = "oncroc-atl-geocoder/1.0";
	private static final String BASE = "https://nominatim.openstreetmap.org";

	private final Locale locale;

	public Geocoder(Context context, Locale locale) {
		this.locale = locale != null ? locale : Locale.getDefault();
	}

	public Geocoder(Context context) {
		this(context, Locale.getDefault());
	}

	public static boolean isPresent() {
		return true;
	}

	public List<Address> getFromLocation(double latitude, double longitude, int maxResults)
	        throws IOException {
		if (maxResults <= 0)
			throw new IllegalArgumentException("maxResults must be positive");
		String url = BASE + "/reverse?lat=" + latitude + "&lon=" + longitude
			+ "&format=jsonv2&zoom=18&addressdetails=1&accept-language=" + locale.getLanguage();
		JSONObject result = fetchJsonObject(url);
		List<Address> addresses = new ArrayList<Address>();
		if (result != null && !result.has("error"))
			addresses.add(toAddress(result));
		return addresses;
	}

	public List<Address> getFromLocationName(String locationName, int maxResults)
	        throws IOException {
		return getFromLocationName(locationName, maxResults, 0, 0, 0, 0);
	}

	public List<Address> getFromLocationName(String locationName, int maxResults,
	                                         double lowerLeftLatitude, double lowerLeftLongitude,
	                                         double upperRightLatitude, double upperRightLongitude)
	        throws IOException {
		if (maxResults <= 0)
			throw new IllegalArgumentException("maxResults must be positive");
		StringBuilder url = new StringBuilder(BASE + "/search?format=jsonv2&limit=" + maxResults
			+ "&addressdetails=1&accept-language=" + locale.getLanguage()
			+ "&q=" + URLEncoder.encode(locationName, "UTF-8"));
		if (lowerLeftLatitude != 0 || lowerLeftLongitude != 0
		        || upperRightLatitude != 0 || upperRightLongitude != 0) {
			url.append("&viewbox=").append(lowerLeftLongitude).append(',')
				.append(upperRightLatitude).append(',')
				.append(upperRightLongitude).append(',')
				.append(lowerLeftLatitude)
				.append("&bounded=1");
		}
		JSONArray results = fetchJsonArray(url.toString());
		List<Address> addresses = new ArrayList<Address>();
		if (results != null) {
			for (int i = 0; i < results.length(); i++) {
				JSONObject item = results.optJSONObject(i);
				if (item != null)
					addresses.add(toAddress(item));
			}
		}
		return addresses;
	}

	private Address toAddress(JSONObject json) {
		Address address = new Address(locale);
		try {
			address.setLatitude(json.optDouble("lat", 0));
			address.setLongitude(json.optDouble("lon", 0));
		} catch (Exception ignored) {
		}
		String displayName = json.optString("display_name", null);
		if (displayName != null && !displayName.isEmpty()) {
			address.setFeatureName(displayName.split(",")[0].trim());
			address.setAddressLine(0, displayName);
		}
		JSONObject parts = json.optJSONObject("address");
		if (parts != null) {
			address.setCountryName(parts.optString("country", null));
			address.setAdminArea(parts.optString("state", null));
			address.setSubAdminArea(parts.optString("county", null));
			address.setLocality(firstNonNull(parts, "city", "town", "village"));
			address.setSubLocality(parts.optString("suburb", null));
			address.setThoroughfare(joinParts(parts.optString("road", null),
				parts.optString("house_number", null), " "));
			address.setPostalCode(parts.optString("postcode", null));
		}
		return address;
	}

	private String firstNonNull(JSONObject object, String... keys) {
		for (String key : keys) {
			String value = object.optString(key, null);
			if (value != null && !value.isEmpty())
				return value;
		}
		return null;
	}

	private String joinParts(String a, String b, String separator) {
		if (a == null)
			return b;
		if (b == null)
			return a;
		return a + separator + b;
	}

	private JSONObject fetchJsonObject(String url) throws IOException {
		String body = fetch(url);
		try {
			return new JSONObject(body);
		} catch (Exception e) {
			throw new IOException("Invalid geocoder response", e);
		}
	}

	private JSONArray fetchJsonArray(String url) throws IOException {
		String body = fetch(url);
		try {
			return new JSONArray(body);
		} catch (Exception e) {
			throw new IOException("Invalid geocoder response", e);
		}
	}

	private String fetch(String url) throws IOException {
		HttpURLConnection connection =
			(HttpURLConnection) new URL(url).openConnection();
		connection.setRequestProperty("User-Agent", USER_AGENT);
		connection.setConnectTimeout(10000);
		connection.setReadTimeout(10000);
		try {
			InputStream in = connection.getInputStream();
			java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
			byte[] buffer = new byte[8192];
			int read;
			while ((read = in.read(buffer)) != -1)
				out.write(buffer, 0, read);
			in.close();
			return new String(out.toByteArray(), StandardCharsets.UTF_8);
		} finally {
			connection.disconnect();
		}
	}
}
