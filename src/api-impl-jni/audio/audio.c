#include <alsa/asoundlib.h>

#include "audio.h"

void helper_hw_params_init(snd_pcm_t *pcm_handle, snd_pcm_hw_params_t *params, unsigned int rate, int channel_config, snd_pcm_format_t format, unsigned int *channels)
{
	int ret;

	/* Android channel masks are bitfields of channel
	 * positions (CHANNEL_OUT_MONO is 4, CHANNEL_OUT_STEREO
	 * is 12), so the channel count is the popcount, not a
	 * switch on legacy configuration constants. */
	{
		unsigned int count = 0;
		unsigned int mask = (unsigned int)channel_config;

		while (mask) {
			count += mask & 1u;
			mask >>= 1;
		}
		*channels = count > 0 ? count : 1;
	}

	snd_pcm_hw_params_any(pcm_handle, params);

	ret = snd_pcm_hw_params_set_access(pcm_handle, params, SND_PCM_ACCESS_RW_INTERLEAVED);
	if (ret < 0)
		printf("ERROR: Can't set interleaved mode. %s\n", snd_strerror(ret));

	ret = snd_pcm_hw_params_set_format(pcm_handle, params, format);
	if (ret < 0)
		printf("ERROR: Can't set format. %s\n", snd_strerror(ret));

	ret = snd_pcm_hw_params_set_channels(pcm_handle, params, *channels);
	if (ret < 0)
		printf("ERROR: Can't set channels number. %s\n", snd_strerror(ret));

	ret = snd_pcm_hw_params_set_rate_near(pcm_handle, params, &rate, 0);
	if (ret < 0)
		printf("ERROR: Can't set rate. %s\n", snd_strerror(ret));
}
