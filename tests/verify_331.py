from pathlib import Path
root=Path(__file__).resolve().parents[1]
s=(root/'app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
t=(root/'app/src/main/java/com/pianyu/notes/DesignTokens.java').read_text()
g=(root/'app/build.gradle').read_text()
assert 'NOTE_PAD=12' in t and 'NOTE_GAP=9' in t and 'NOTE_VERTICAL=11' in t
assert 'binding.tags.getVisibility()==View.VISIBLE?SM:0' in s
assert 'b.tags.getChildCount()==0?0:SM' in s
assert 'bookFilter==book.id?View.GONE:View.VISIBLE' in s
assert "versionName '3.3.1'" in g
print('v3.3.1 source assertions passed')
