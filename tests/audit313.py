from pathlib import Path
p=Path('app/src/main/java/com/pianyu/notes')
k=(p/'Knowledge.java').read_text()
t=(p/'TagJobs.java').read_text()
m=(p/'MainActivity.java').read_text()
d=(p/'DesktopJobs.java').read_text()
assert 'metaKey.startsWith("candidate_seen:")' in k
assert 'metaKey.startsWith("candidate:")' in k
assert 'if(running||!enabled()||!vault.configured())return;' in t
assert '()->!batchStop&&enabled()&&vault.configured()' in t
assert '请先开启 AI 自动标签' in m
assert 'last_polish_error' in d
print('PASS audit313: candidate metadata, consent guard, desktop error status')
