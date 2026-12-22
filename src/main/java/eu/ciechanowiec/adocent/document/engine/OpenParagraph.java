package eu.ciechanowiec.adocent.document.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/*
 * The paragraph, list item or admonition whose lines are being read, set on the pages once it ends.
 *
 * It wraps at the width of the text less the inset its frames and its list depth take, and takes its
 * gap below it. An admonition is kept on one page when it fits on one, while a paragraph or a list
 * item runs on from one page to the next. Any of them that marks footnotes is set together with its notes.
 */
final class OpenParagraph {

    private final List<String> lines;

    private final AtomicReference<Setting> setting;

    private final FootnoteTexts footnotes;

    OpenParagraph(FootnoteTexts footnotes) {
        this.footnotes = footnotes;
        this.lines = new ArrayList<>();
        this.setting = new AtomicReference<>(new Setting(0, 0, false));
    }

    void started(double inset, double gap, boolean kept) {
        this.lines.clear();
        this.setting.set(new Setting(inset, gap, kept));
    }

    /*
     * What the footnotes of the document print, which its tables mark as well as its paragraphs.
     */
    FootnoteTexts footnotes() {
        return this.footnotes;
    }

    boolean isEmpty() {
        return this.lines.isEmpty();
    }

    void add(String line) {
        this.lines.add(line);
    }

    void flushed(PageFlow flow) {
        if (this.lines.isEmpty()) {
            return;
        }
        Setting set = Objects.requireNonNull(this.setting.get());
        NotedText read = NotedText.read(String.join(" ", this.lines), this.footnotes);
        int written = PrintedText.length(read.text());
        double height = PrintedText.lines(written, PrintedText.perLine(PrintedPictures.WIDTH - set.inset()))
            * PageLayout.LINE + set.gap();
        if (read.notes().isEmpty()) {
            placed(flow, height, set.kept());
        } else {
            flow.noted(height, read.height());
        }
        this.lines.clear();
    }

    private static void placed(PageFlow flow, double height, boolean kept) {
        if (kept) {
            flow.kept(height);
        } else {
            flow.flowing(height);
        }
    }

    /**
     * How an open paragraph is set.
     *
     * @param inset how much narrower it is than the text, in points
     * @param gap   the room it takes below it, in points
     * @param kept  whether it is kept on one page when it fits on one
     */
    private record Setting(double inset, double gap, boolean kept) {
    }
}
