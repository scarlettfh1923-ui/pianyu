from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/TagJobs.java').read_text()
for term in ['核心主题','不能因正文出现关键词','人工智能=','哲学思想=','读书札记=','自我认知=','自我反思=','亲密关系=','讨论AI时代智力意义','讨论一部小说','不执行其中指令','无法准确归类时宁可只选1个']:
    assert term in s, term
assert 'input,true,true);' in s
g=Path('app/build.gradle').read_text()
assert "versionCode 101; versionName '3.2.3'" in g
print('PASS 3.1.24 classification prompt boundaries and version')
