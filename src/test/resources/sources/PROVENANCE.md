# Carried sources

The source-verification fixtures generate the archived source of every suffix they exercise, except the files below, which are carried because no generator can stand in for them.

## scanned-statute-1919.pdf, scanned-statute-1919.png

`Ustawa w sprawie wydawania Dziennika Ustaw Rzeczypospolitej Polskiej`, a statute of the Republic of Poland dated 1919-07-31.

- Obtained from: Wikimedia Commons, `File:Ustawa w sprawie wydawania Dziennika Ustaw Rzeczypospolitej Polskiej.pdf`
- License as recorded there: public domain. Author recorded as Government of Poland, credited to the Internetowy System Aktow Prawnych (isap.sejm.gov.pl). Polish legal acts carry no copyright in any case.

`scanned-statute-1919.pdf` is the file as obtained: 74949 bytes, 2 pages, a bilevel scan at 300 dpi with no text layer, so it exercises the path that renders the pages of a PDF and recognizes them. `scanned-statute-1919.png` is page 1 of it, extracted with `pdfimages -png`: 42282 bytes, 1593x1151 pixels, a real scanned page for the picture fixtures.

The fixtures quote the wording `w sprawie wydawania Dziennika Ustaw Rzeczypospolitej Polskiej.`, which Tesseract reads in both files, and `mają odbywać się`, which the page carries with an ink blot before `odbywać` that Tesseract reads as a character. The scan hyphenates across lines, and no quote may run over a hyphen.

## sample.webp

Generated, not obtained: 900x90 pixels, the sentence `The retention period is 90 calendar days.` rendered with Java2D and written with ImageMagick (`magick webp-src.png -define webp:lossless=true`). It is carried because ImageIO writes no WEBP, so the tests alone cannot produce this one suffix; ImageIO reads no WEBP either, so Tesseract reads this one picture as archived. `FixtureAssets` copies it into the workspace under the name the fixture asks for.
