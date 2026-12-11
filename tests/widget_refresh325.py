from pathlib import Path
m=Path('app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
w=Path('app/src/main/java/com/pianyu/notes/DesktopWidgets.java').read_text()
for fragment in ['store.trash(id,false);DesktopWidgets.refresh(this);','store.trash(id,true);DesktopWidgets.refresh(this);','drafts.edit().remove(key).apply();DesktopWidgets.refresh(this);','voice.added(saved);DesktopWidgets.refresh(this);']:
    assert fragment in m,fragment
assert 'for(int id:ids){Bundle opts=' in w
assert 'try{Store store=VoiceJobs.get(c).store;' in w
assert 'catch(Exception e){title="片羽";body="暂时无法读取";' in w
assert "versionCode 101; versionName '3.2.3'" in Path('app/build.gradle').read_text()
print('PASS widget refresh after create, restore, trash and voice save; safe widget storage read')
