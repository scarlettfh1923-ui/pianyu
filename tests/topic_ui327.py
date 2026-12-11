from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
assert 'private int topicEvolutionDays=30;' in s
assert 'topicEvolutionDays=days;' in s
assert 'private void topicEvolution(){topicEvolution(topicEvolutionDays);}' in s
assert 'topicEvolutionBar(item,"近期",t.newer,t.newerTotal,ACCENT)' in s
assert 'topicEvolutionBar(item,"前期",t.older,t.olderTotal,LINE)' in s
assert 'bar.setProgress(total<=0?0:(int)Math.round(1000d*count/total))' in s
assert 'd.add(overview,item)' in s
assert 'topicEvolutionNotes(t,start,middle,end)' in s
assert "versionCode 101; versionName '3.2.3'" in Path('app/build.gradle').read_text()
print('PASS v3.1.27 compact comparison bars and period retention')
