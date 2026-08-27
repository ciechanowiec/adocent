# Carried sources

The source-verification fixtures generate the archived source of every suffix they exercise, except the files below, which are carried because no generator can stand in for them.

## scanned-statute-1919.pdf, scanned-statute-1919.png

`Ustawa w sprawie wydawania Dziennika Ustaw Rzeczypospolitej Polskiej`, a statute of the Republic of Poland dated 1919-07-31.

- Obtained from: Wikimedia Commons, `File:Ustawa w sprawie wydawania Dziennika Ustaw Rzeczypospolitej Polskiej.pdf`
- License as recorded there: public domain. Author recorded as Government of Poland, credited to the Internetowy System Aktow Prawnych (isap.sejm.gov.pl). Polish legal acts carry no copyright in any case.

`scanned-statute-1919.pdf` is the file as obtained: 74949 bytes, 2 pages, a bilevel scan at 300 dpi with no text layer, so it exercises the path of a PDF whose text cannot be extracted. `scanned-statute-1919.png` is page 1 of it, extracted with `pdfimages -png`: 42282 bytes, a real scanned page for the picture fixtures.

The fixtures quote the wording `w sprawie wydawania Dziennika Ustaw Rzeczypospolitej Polskiej.`, which Tesseract reads in the page, and `umieszczone w Dzienniku Ustaw`, which the page carries but Tesseract reads with a bracket in place of the `U`. The scan hyphenates across lines, and no quote may run over a hyphen.

## sample.webp.base64

Generated, not obtained: 900x90 pixels, the sentence `The retention period is 90 calendar days.` rendered with Java2D and written with ImageMagick (`magick webp-src.png -define webp:lossless=true`). It is carried because ImageIO writes no WEBP, so the tests alone cannot produce this one suffix, and it is carried encoded because the line-ending check of the build reads a `.webp` file as text. `FixtureAssets` decodes it into the workspace as `sample.webp`.
