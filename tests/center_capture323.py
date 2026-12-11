from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
assert 'private static final String[] TABS={"笔记","回顾","洞察","我的"}' in s
assert 'for(int i=0;i<5;i++)' in s and 'if(i==2)' in s
assert 'd.captureNavigationButton(()->edit(null)' in s
assert 'startRecording();});' in s
assert 'i<2?i:i+1' in s
assert 'captureAnchor=((FrameLayout)bar.getChildAt(2)).getChildAt(0)' in s
assert 'pageLayer.addView(pageScroll,new LinearLayout.LayoutParams(-1,0,1));' in s
assert 'new GlassDock(' not in s and 'composer();' not in s
assert 'AppMotion.screenBounds(captureAnchor!=null?captureAnchor:root)' in s
assert "versionCode 101; versionName '3.2.3'" in Path('app/build.gradle').read_text()
print('PASS v3.2.3 center capture navigation and gesture wiring')
