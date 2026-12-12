package eu.ciechanowiec.adocent.convert.docx.writer.body;

/**
 * The number a footnote opens with, inside the note itself.
 *
 * <p>The mark is written as a run laid out over several lines, the one shape of a run in the notes
 * that is not written on a single line.
 */
record FootnoteMark() implements Inline {

    @Override
    public void written(Runs runs) {
        runs.markup(
            "<w:r>\n  <w:rPr>\n    <w:rStyle w:val=\"" + Footnote.STYLE
                + "\" />\n  </w:rPr>\n  <w:footnoteRef />\n</w:r>"
        );
    }

    @Override
    public String text() {
        return "";
    }
}
