package eu.ciechanowiec.adocent.rule.source.pdf;

import eu.ciechanowiec.adocent.rule.source.search.SuperscriptText;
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
        return this.words().isEmpty() ? "" : SuperscriptText.marked(this.joined());
    }

    private String joined() {
        StringBuilder text = new StringBuilder();
        PdfWord baseline = this.words().getFirst();
        PdfWord previous = baseline;
        text.append(baseline.text());
        for (PdfWord word : this.words().subList(1, this.words().size())) {
            boolean raised = word.raised(baseline);
            text.append(appended(word, previous, raised));
            baseline = raised ? baseline : word;
            previous = word;
        }
        return text.toString();
    }

    private static String appended(PdfWord word, PdfWord previous, boolean raised) {
        String separator = word.attached(previous) ? "" : " ";
        return separator + (raised ? "^" + word.text() + "^" : word.text());
    }
}
