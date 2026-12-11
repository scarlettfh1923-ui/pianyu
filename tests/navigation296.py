from pathlib import Path
p=Path('app/src/main/java/com/pianyu/notes')
s=(p/'MainActivity.java').read_text()
checks={
 'Toolbar delegates to system back':'"返回",()->onBackPressed()' in s,
 'Search toolbar delegates to system back':'"退出搜索",()->onBackPressed()' in s,
 'Draft checkpoint on stop':'super.onStop();persistDraft();' in s,
 'Draft checkpoint before detail exit':'persistDraft();hideKeyboard();' in s,
 'Nested note parent stack':'noteBack.push(' in s and 'noteBack.pop().run()' in s,
 'Review collection offset restored':'restoreScroll(pageScroll,reviewNoteOffset,0,0)' in s,
 'Trash offset restored':'restoreScroll(pageScroll,trashNoteOffset,0,0)' in s,
 'Recording still finalized on stop':'if(recording)finishCapture(false);stopPlayer();' in s,
 'Scroll dependent toolbar elevation':'y>0?HEADER_LIFT:0' in s,
 'Return motion respects preference':'if(fromDetail&&d.motion())' in s,
}
for name,ok in checks.items():
 assert ok,name
 print('PASS static integration: '+name)
