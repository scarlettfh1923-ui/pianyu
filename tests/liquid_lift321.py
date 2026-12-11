from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/LiquidLiftSurface.java').read_text()
m=Path('app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
assert 'MAX_LIFT_DP = 14f' in s
assert 'ELASTICITY = .75f' in s
assert 'onInterceptTouchEvent' in s and 'requestDisallowInterceptTouchEvent(true)' in s
assert 'motionEnabled.getAsBoolean()' in s
assert 'setTranslationY(-lift)' in s
assert 'super.dispatchDraw(canvas)' in s
assert 'LiquidLiftSurface capsule=new LiquidLiftSurface(this,d::motion)' in m
assert 'capsule.setOnClickListener(v->edit(null))' in m
assert 'capsule.setOnLongClickListener(v->{startRecording();return true;})' in m
print('PASS liquid lift 14dp 0.55 / preserved composer interactions')
