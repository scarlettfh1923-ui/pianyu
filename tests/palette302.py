from pathlib import Path
import re
p=Path('app/src/main/java/com/pianyu/notes')
t=dict((k,int(v,16)) for k,v in re.findall(r'(\w+)=0xFF([0-9A-Fa-f]{6})',(p/'DesignTokens.java').read_text()))
def lum(n):
 c=[((n>>i)&255)/255 for i in (16,8,0)]
 return sum(w*(x/12.92 if x<=.04045 else ((x+.055)/1.055)**2.4) for w,x in zip((.2126,.7152,.0722),c))
for a,b in [('SOFT_ACCENT_INK','TINT'),('AI_INK','AI_TINT'),('AMBER_INK','AMBER_TINT'),('SLATE_INK','SLATE_TINT'),('WARM_INK','WARM_TINT'),('INK','AI_TINT')]:
 x,y=sorted((lum(t[a]),lum(t[b])));ratio=(y+.05)/(x+.05);assert ratio>=4.5,(a,b,ratio);print(f'PASS palette contrast {a}/{b}: {ratio:.2f}:1')
