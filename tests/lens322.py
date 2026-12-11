from pathlib import Path
root=Path(__file__).resolve().parents[1]
s=(root/'app/src/main/java/com/pianyu/notes/GlassDock.java').read_text()
assert 'lens.draw(c,rawBackdrop' in s
assert 'Build.VERSION.SDK_INT>=33' in s
assert 'rawBackdrop=Bitmap.createBitmap' in s
assert 'dest.set(0,-pad' in s
assert 'lensRect.exactCenterX()' in s
assert 'rawBackdrop=null;lens=null' in s
print('lens322 static checks passed')
