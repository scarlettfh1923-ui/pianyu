from pathlib import Path
root=Path(__file__).resolve().parents[1]
a=(root/'app/src/main/java/com/pianyu/notes/DesktopWidgets.java').read_text()
b=(root/'app/src/main/java/com/pianyu/notes/CaptureWidget.java').read_text()
assert 'desktop_summary_compact' in a and 'OPTION_APPWIDGET_MIN_HEIGHT' in a
assert 'capture_widget_compact' in b and 'OPTION_APPWIDGET_MIN_HEIGHT' in b
for name in ['desktop_summary_compact.xml','capture_widget_compact.xml']:
 import xml.etree.ElementTree as ET
 ET.parse(root/'app/src/main/res/layout'/name)
print('widget322 OK')
