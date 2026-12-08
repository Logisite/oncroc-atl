package android.hardware.camera2.params;

import android.util.Range;
import android.util.Size;
import android.view.Surface;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/* Stream configurations measured from the device's V4L2
 * formats. Frame durations are not queried (0 returned);
 * high-speed and input configurations are empty, matching
 * a camera with no such modes. */
public final class StreamConfigurationMap {

	private final Map<Integer, List<Size>> sizesByFormat = new LinkedHashMap<Integer, List<Size>>();

	public StreamConfigurationMap() {
	}

	public void addSizes(int imageFormat, Size[] sizes) {
		List<Size> list = sizesByFormat.get(imageFormat);
		if (list == null) {
			list = new ArrayList<Size>();
			sizesByFormat.put(imageFormat, list);
		}
		if (sizes != null) {
			for (Size size : sizes)
				if (size != null && !list.contains(size))
					list.add(size);
		}
	}

	public int[] getOutputFormats() {
		int[] result = new int[sizesByFormat.size()];
		int i = 0;
		for (Integer format : sizesByFormat.keySet())
			result[i++] = format;
		return result;
	}

	public Size[] getOutputSizes(int format) {
		List<Size> sizes = sizesByFormat.get(format);
		return sizes != null ? sizes.toArray(new Size[sizes.size()]) : null;
	}

	public <T> Size[] getOutputSizes(Class<T> klass) {
		return new Size[0];
	}

	public Size[] getHighResolutionOutputSizes(int format) {
		return null;
	}

	public boolean isOutputSupportedFor(int format) {
		return sizesByFormat.containsKey(format);
	}

	public boolean isOutputSupportedFor(Surface surface) {
		return false;
	}

	public int[] getInputFormats() {
		return new int[0];
	}

	public Size[] getInputSizes(int format) {
		return null;
	}

	public int[] getValidOutputFormatsForInput(int inputFormat) {
		return new int[0];
	}

	public long getOutputMinFrameDuration(int format, Size size) {
		return 0;
	}

	public <T> long getOutputMinFrameDuration(Class<T> klass, Size size) {
		return 0;
	}

	public long getOutputStallDuration(int format, Size size) {
		return 0;
	}

	public <T> long getOutputStallDuration(Class<T> klass, Size size) {
		return 0;
	}

	public Size[] getHighSpeedVideoSizes() {
		return new Size[0];
	}

	public Size[] getHighSpeedVideoSizesFor(Range<Integer> fpsRange) {
		return new Size[0];
	}

	public Range<Integer>[] getHighSpeedVideoFpsRanges() {
		return new Range[0];
	}

	public Range<Integer>[] getHighSpeedVideoFpsRangesFor(Size size) {
		return new Range[0];
	}

	@Override
	public boolean equals(Object other) {
		if (this == other)
			return true;
		if (!(other instanceof StreamConfigurationMap))
			return false;
		return sizesByFormat.equals(((StreamConfigurationMap) other).sizesByFormat);
	}

	@Override
	public int hashCode() {
		return sizesByFormat.hashCode();
	}
}
