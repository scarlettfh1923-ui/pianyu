from pathlib import Path
s=Path('app/src/main/java/com/pianyu/notes/MainActivity.java').read_text()
for name,ok in [('shell hides reused navigation in search', 'if(InteractionRules.showPrimaryNavigation(isDetail,searchMode,trash))bottom();else if(navigationBar!=null)navigationBar.setVisibility(View.GONE)' in s),('empty search does not list all notes','if(searchMode&&SearchRanges.terms(query).isEmpty()){' in s and 'return;}' in s.split('if(searchMode&&SearchRanges.terms(query).isEmpty()){',1)[1].split('List<Store.Note> notes=',1)[0]),('search restores prior query and scroll','query=previousQuery;limit=searchLimit;nav.save(0,searchOffset)' in s),('search starts with empty query','previousQuery=query;query="";searchMode=true' in s),('search does not show composer','new GlassDock(' not in s and 'pageLayer.addView(pageScroll' in s)]:
 assert ok,name
 print('PASS RC8 '+name)
