from pathlib import Path
p=Path('app/src/main/java/com/pianyu/notes')
m=(p/'MainActivity.java').read_text(); d=(p/'Design.java').read_text(); k=(p/'Knowledge.java').read_text(); j=(p/'TagJobs.java').read_text()
for name,ok in [('shared insight inset','d.pad(header,NOTE_PAGE,MD,NOTE_PAGE,XS)' in m),('both edge actions',all('d.edgeAction("'+x in m for x in ['历史洞察','新建洞察'])),('single line edge action','t.setSingleLine(true)' in d),('missing only SQL','NOT EXISTS(SELECT 1 FROM note_tags t WHERE t.note=n.id)' in k),('write guard','if(!tags(note).isEmpty())return false' in k),('credential guard','credential.equals(session())' in j),('explicit consent','完整正文将发送至 DeepSeek' in m),('settings grouping','d.add(knowledgeCard,d.setting("收藏笔记"' in m)]:
 assert ok,name
 print('PASS static integration:',name)
