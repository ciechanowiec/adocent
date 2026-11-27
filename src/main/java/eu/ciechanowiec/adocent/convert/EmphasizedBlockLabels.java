package eu.ciechanowiec.adocent.convert;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.MatchResult;
import lombok.experimental.UtilityClass;

/**
 * The label of a block, set apart from the prose it stands above and named for the correction that
 * sizes it.
 *
 * <p>A block that carries a label renders it as DocBook's title of a formal paragraph, quotation or
 * table, and the DOCX writer can emit each as ordinary body text. The
 * label then reads as the first sentence of the block rather than as its name, which is the one thing
 * a label is for. The two formats that do distinguish it set it in italic and smaller than the prose,
 * and so does this.
 *
 * <p>The label is marked here, in the intermediate, rather than in the written document, because by
 * the time the document is written the label is a paragraph like any other and nothing in it says it
 * was ever a label. An anchor is left on each one, which the writer carries through as a bookmark and
 * which is how the paragraph is found again. The bookmark points at nothing, so the correction that
 * drops every anchor nothing refers to takes it away again at the end.
 *
 * <p>Table titles are marked too, because the writer can give their plain paragraphs the compact
 * body style instead of the caption style. So are the titles of an admonition, which the writer sets
 * as plain body text beneath the admonition's label, of a sidebar and of a list of callouts. Figures
 * retain their own style, and the label of an example is deliberately upright, its colour and its box
 * having named it already.
 */
@UtilityClass
final class EmphasizedBlockLabels {

    static final String ANCHOR = "adocentlabel";

    private static final XmlRewrite LABELS = new XmlRewrite(
        "(?U)(<(?:formalpara|blockquote|table|sidebar|calloutlist|note|tip|important|warning|caution)\\b[^>]*>"
            + "\\s*<title>)(.*?)(</title>)"
    );

    private static final String OPENING = "<emphasis>";

    private static final String CLOSING = "</emphasis>";

    /**
     * Marks the label of every formal paragraph, quotation and table.
     *
     * @param docbook the intermediate the DOCX writer is to read
     * @return the intermediate, with every such label marked and anchored
     */
    static String applied(String docbook) {
        String anchor = anchor(docbook);
        AtomicInteger counted = new AtomicInteger();
        return LABELS.in(docbook, label -> emphasized(label, anchor, counted.incrementAndGet()));
    }

    /*
     * An anchor the document does not already say, so that marking it introduces no second meaning
     * for a name the author wrote.
     */
    private static String anchor(String docbook) {
        StringBuilder anchor = new StringBuilder(ANCHOR);
        while (docbook.contains(anchor)) {
            anchor.append('x');
        }
        return anchor.toString();
    }

    /*
     * A label already marked throughout is emphasised no further, so that a source which emphasised
     * the whole of it is not marked twice over. It is anchored either way, because what the anchor
     * says is that the paragraph is a label, not that this was what marked it.
     */
    private static String emphasized(MatchResult label, String anchor, int counted) {
        String title = label.group(2);
        String marked = title.startsWith(OPENING) && title.endsWith(CLOSING)
            ? title
            : OPENING + title + CLOSING;
        return label.group(1) + "<anchor xml:id=\"" + anchor + counted + "\"/>" + marked + label.group(3);
    }
}
