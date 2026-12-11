from pathlib import Path
root=Path('app/src/main/java/com/pianyu/notes')
recovery=(root/'RecordingRecovery.java').read_text()
recorder=(root/'Recorder.java').read_text()
gradle=Path('app/build.gradle').read_text()
assert '无法建立录音恢复保护' in recovery
assert 'active.add(f.getAbsolutePath());' in recovery
assert recovery.index('pending.createNewFile()') < recovery.index('active.add(f.getAbsolutePath());')
assert 'RecordingRecovery.finish(file,true);throw e;' in recorder
assert "versionCode 101; versionName '3.2.3'" in gradle
print('PASS 3.1.0 recorder recovery startup fail-safe and release metadata')
