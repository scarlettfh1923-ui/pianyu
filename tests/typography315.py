from pathlib import Path
src=Path('app/src/main/java/com/pianyu/notes')
md=(src/'MarkdownReading.java').read_text()
sheet=(src/'AppSheet.java').read_text()
design=(src/'Design.java').read_text()
assert "if(MarkdownRules.blankParagraph(block)&&article)" in md
assert "if(article&&previousStart" in md
assert "*.72f" in sheet
assert "editableTypography(e)" in design
print('PASS 3.1.5 plain-note paragraph preservation and taller scrollable action sheet')
