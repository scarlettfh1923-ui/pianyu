from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/TagJobs.java').read_text()
method=s.split('private JSONObject classify(',1)[1].split('synchronized void reclassify()',1)[0]
assert method.count('api.chat(')==1, 'one paid reasoning request per note'
assert 'new JSONObject(answer)' in method
assert 'getJSONArray("ids").length()>3' in method
assert 'credential.equals(session())' in s, 'batch checks consent version'
assert 'safeError(e)' in s
assert 'e.getMessage()' in s and 'return "请求未完成"' in s
print('PASS audit314: one-call classification, consent cancellation, safe errors')
