from pathlib import Path
p=Path('app/src/main/java/com/pianyu/notes')
m=(p/'MainActivity.java').read_text(); j=(p/'TagJobs.java').read_text()
for name,ok in [('remove redundant keyword UI','近期关键词' not in m and 'Related.keywords(' not in m),('preserve topic navigation','ReviewVisual.topic(' in m),('empty batch guard','没有待补全标签的笔记' in m),('persist batch status','putString("batch_tag_status",batchStatus)' in j),('avoid generic labels','避免泛化词' in j)]:
 assert ok,name
 print('PASS static integration:',name)
