# 2.8.9 RC1
- Separate flomo ZIP import entry; transactional note insertion and rollback cleanup, original M4A and transcript retained, SHA-256 audio naming, duplicate matching on creation/original/transcript/audio.
- Archive read/write supports M4A header validation; restore preserves stored M4A duration. M4A re-transcription not supported.
- Real sample: 106 notes, 71 audio files, 33 multi-paragraph notes; all tags empty. No image sample. Unsupported attachments rejected rather than silently discarded. Timestamp assumes Asia/Shanghai.
- Host tests and Java syntax only; Android type checking, database import, repeat import, playback, visual layout and backup roundtrip not executed. Performance and orphan recording recovery deferred. M4A header check is not full media validation. No user sample included in source.
