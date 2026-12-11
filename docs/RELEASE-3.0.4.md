# 3.0.4
- Recover explicitly marked interrupted recordings on next main activity launch; retain original audio samples and repair canonical WAV length fields. No automatic upload of recovered recordings.
- Avoid duplicate recovery for audio already referenced by notes (including trash). Existing unmarked orphan recordings are not scanned.
- Improve voice-specific glossary prompt; original ASR remains unchanged. Existing official endpoint and segment cache unchanged.
- Fix 3.0.3 feather sizing design lint. No layout changes.
- Limitations: recovery requires a successfully created marker and recognizable header; no Android build/device or live API validation. No background recording service added.
