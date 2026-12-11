# 2.8.7 RC1
Base: 2.8.6 RC1. Version code 35.
- Recorder writes and syncs WAV headers every five seconds, restores the append offset, and syncs final header. A killed process can still leave an orphan audio file; automatic recovery is not implemented. Sync latency on physical devices remains untested.
- Process-wide manual polish reservation prevents overlapping voice pipeline and manual polish for the same note; release in finally. Manual request rechecks body before sending and credentials before saving.
- Voice queue checks credential generation before starting, around ASR chunks, and before saving polish. Existing consent checks retained. In-flight HTTP requests cannot be recalled.
- No schema, visual design, or AI endpoint changes. Existing retry and original-text preservation retained. Draft persistence unchanged.
- Added three JVM checkpoint timing assertions. Android integration, device recording, API calls and full Android compilation not verified.
