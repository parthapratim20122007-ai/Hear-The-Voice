# Hear The Voice

A fresh Android text reader, independent of SunoPad-Hear.

## Features
- Paste or type chat text.
- Native Android TextToSpeech playback with no mandatory API key.
- Play, pause/resume, stop, and speech-speed control.
- Long text is split into smaller sections.
- User's text is spoken as provided; the app does not translate or summarize it.

Voice quality and Hindi-English code-switching depend on the voices installed on the phone. The initial build prioritizes reliable local playback. Cloud voices can be added after API access and real-device behaviour are verified.

## Build
Open in Android Studio, sync Gradle, then choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
Minimum SDK: 23.
