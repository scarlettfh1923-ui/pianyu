from pathlib import Path
root=Path('app/src/main');j=root/'java/com/pianyu/notes'
a=(j/'CaptureWidget.java').read_text();b=(j/'DesktopWidgets.java').read_text()
assert 'id*2+1' in a and 'id*2' in a
assert 'onAppWidgetOptionsChanged' in a and 'onAppWidgetOptionsChanged' in b
assert 'getSharedPreferences("desktop"' in (j/'DesktopJobs.java').read_text()
assert '内容默认隐藏' in b
assert 'widget_action_text' in (root/'res/layout/capture_widget.xml').read_text()
print('PASS v3.0.9 widget behavior checks')
