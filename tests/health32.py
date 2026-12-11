from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
manifest=Path('app/src/main/AndroidManifest.xml').read_text()
gradle=Path('app/build.gradle').read_text()
assert "versionCode 101; versionName '3.2.3'" in gradle
assert 'android:allowBackup="false"' in manifest
assert 'android:usesCleartextTraffic="false"' in manifest
assert 'private void topicEvolution(int days)' in s
assert '主题比较暂时不可用，请稍后重试。原始笔记未被修改。' in s
assert '主题笔记读取失败' in s
assert 'bar.setContentDescription(period+' in s
assert '这一周期没有该主题的记录。' in s
assert '重新计算' in s
print('PASS v3.2 static health-check regression')
