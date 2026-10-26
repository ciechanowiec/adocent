package eu.ciechanowiec.adocent.rule.source;

import java.util.List;

/**
 * A line of PDF words with superscript geometry retained in readable caret notation.
 *
 * @param words the words in reading order
 */
record PdfLine(List<PdfWord> words) {

    PdfLine {
        words = List.copyOf(words);
    }

    /**
     * Joins the ordinary words and attaches raised runs and the punctuation that follows them.
     *
     * @return the line with superscript characters marked
     */
    String text() {
        StringBuilder text = new StringBuilder();
        if (!this.words().isEmpty()) {
            PdfWord baseline = this.words().getFirst();
            PdfWord previous = baseline;
            text.append(baseline.text());
            for (PdfWord word : this.words().subList(1, this.words().size())) {
                boolean raised = word.raised(baseline);
                String separator = word.attached(previous) ? "" : " ";
                text.append(separator).append(raised ? "^" + word.text() + "^" : word.text());
                baseline = raised ? baseline : word;
                previous = word;
            }
        }
        return SuperscriptText.marked(text.toString());
    }
}
