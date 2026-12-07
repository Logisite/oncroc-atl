# oncroc-atl

Oncroc-ATL is our fork of the Android Translation Layer (upstream: https://gitlab.com/android_translation_layer/android_translation_layer), diverged to run real Android apps on Linux under the oncroc platform: apps talk to the oncrocd daemon for identity, permissions and services with Android 16 semantics instead of running standalone, app data lives in oncroc's managed layout, and the build targets the current Fedora toolchain (JDK 25). It is GPLv3 like upstream; build and usage details that did not change live in README.upstream.md.
