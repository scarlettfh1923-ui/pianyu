from pathlib import Path
r=Path('app/src/main'); j=r/'java/com/pianyu/notes'
a=(j/'DesktopWidgets.java').read_text();b=(j/'CaptureWidget.java').read_text()
assert 'OPTION_APPWIDGET_MIN_WIDTH' in a and 'setContentDescription' in a
assert '内容默认隐藏' in a and 'setOnClickPendingIntent' in a
assert 'id*2+1' in b
assert 'horizontal|vertical' in (r/'res/xml/capture_widget.xml').read_text()
assert '开始语音记录' in (r/'res/layout/capture_widget.xml').read_text()
print('PASS widget 3.1.21 structural checks')
