from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/DeepSeek.java').read_text()
for term in ['最小必要修改','原样返回','零修改','机械重复','或者','不得改变事实','个人词库']:
 assert term in s,term
assert '忠于原意，而非拘泥于原句' not in s
for path in ['VoiceJobs.java','DesktopJobs.java','MainActivity.java']:
 t=Path('app/src/main/java/com/pianyu/notes',path).read_text()
 assert '.polish(' in t or 'polishPrompt(' in t,path
print('PASS default minimal polish prompt and shared entry points')
