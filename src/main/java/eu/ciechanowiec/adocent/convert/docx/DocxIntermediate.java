package eu.ciechanowiec.adocent.convert.docx;

import java.nio.file.Path;

/**
 * The DocBook a DOCX conversion hands the DOCX writer, together with the marks the written document is
 * corrected by.
 *
 * <p>The labels of blocks are marked before the breaks and the boxed blocks are, because marking a
 * label reads the intermediate as the renderer wrote it, while the breaks and the boxed blocks are
 * read for the marks the written document is corrected against. The callouts of code are numbered
 * after the labels are marked, so that the title of a list of callouts is marked as a label before
 * the list is written out as paragraphs.
 *
 * @param boxed  the intermediate with its boxed blocks marked
 * @param breaks the page breaks and thematic breaks marked in it
 */
record DocxIntermediate(BoxedDocbook boxed, MarkedBreaks breaks) {

    /**
     * Prepares the DocBook a renderer wrote for the DOCX writer.
     *
     * @param rendered the DocBook as the renderer wrote it
     * @return the marked intermediate
     */
    static DocxIntermediate of(String rendered) {
        String labelled = NumberedCallouts.applied(EmphasizedBlockLabels.applied(rendered));
        MarkedBreaks breaks = MarkedBreaks.of(labelled);
        return new DocxIntermediate(BoxedDocbook.in(breaks.marked(labelled)), breaks);
    }

    /**
     * Gives the text the DOCX writer reads.
     *
     * @return the marked intermediate
     */
    String text() {
        return this.boxed().text();
    }

    /**
     * Names the corrections that turn what the writer wrote from this intermediate into the published
     * document.
     *
     * @param target the archive the writer wrote
     * @return the corrections of that archive, not yet applied
     */
    DocxFormatting formatting(Path target) {
        return new DocxFormatting(target, this.boxed().boundaries(), this.breaks());
    }
}
