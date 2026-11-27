package eu.ciechanowiec.adocent.convert;

import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The paragraphs that open a box, set apart from its text and kept with it.
 *
 * <p>A labelled box opens with its label, which arrives in bold and is given the colour of the box
 * here, because nothing the converter reads says what colour a kind of block is drawn in. A title
 * the block carries stands directly beneath the label as a caption, or opens the box where there
 * is no label. Each of these is kept on the page with what follows it, because a label or a title
 * left alone at the foot of a page names nothing on it.
 *
 * @param look how the box is drawn
 */
record BoxOpening(BoxLook look) implements PartTransform {

    private static final String KEEP_NEXT = "<w:keepNext />";

    private static final String CAPTION = "<w:pStyle w:val=\"Caption\" />";

    private static final String RUN_CLOSING = "</w:rPr>";

    private static final XmlRewrite RUNS = new XmlRewrite("(?U)<w:r\\b[^>]*>.*?</w:r>");

    private static final Pattern UNSEEN = Pattern.compile("(?U)(?:\\s|<w:bookmark(?:Start|End)\\b[^>]*/>)*");

    @Override
    public String applied(String xml) {
        return this.look().labelled() ? this.labelled(xml) : titled(xml);
    }

    private String labelled(String xml) {
        return leading(xml).map(
            label -> xml.substring(0, label.start()) + kept(this.colored(label.group()))
                + titled(xml.substring(label.end()))
        ).orElse(xml);
    }

    /*
     * A caption opening what is given is kept with what follows it, and anything else is left as it is.
     */
    private static String titled(String xml) {
        return leading(xml).filter(paragraph -> paragraph.group().contains(CAPTION)).map(
            title -> xml.substring(0, title.start()) + kept(title.group()) + xml.substring(title.end())
        ).orElse(xml);
    }

    /*
     * The paragraph standing first in what is given, with nothing before it but white space and the
     * bookmarks of the block's own identity, which take up no room on the page. A block opening with a
     * table or with another box opens with no paragraph of its own.
     */
    private static Optional<MatchResult> leading(String xml) {
        Matcher paragraph = WordTable.paragraphs().matcher(xml);
        boolean found = paragraph.find() && UNSEEN.matcher(xml.substring(0, paragraph.start())).matches();
        return found ? Optional.of(paragraph.toMatchResult()) : Optional.empty();
    }

    /*
     * A paragraph that declares nothing for itself has properties opened for it, keeping with what
     * follows being one of the things a paragraph may declare.
     */
    private static String kept(String paragraph) {
        if (paragraph.contains("<w:keepNext")) {
            return paragraph;
        }
        return ParagraphProperties.in(paragraph).isPresent() ? ParagraphProperties.opening(paragraph, KEEP_NEXT)
            : declared(paragraph);
    }

    private static String declared(String paragraph) {
        int opening = paragraph.indexOf('>') + 1;
        return paragraph.substring(0, opening) + "<w:pPr>" + KEEP_NEXT + "</w:pPr>" + paragraph.substring(opening);
    }

    /*
     * The colour closes the properties of each run, after the weight the label arrives in, which is
     * where a word processor reads the colour of a run. A run that says nothing about itself has
     * properties opened for it.
     */
    private String colored(String paragraph) {
        String color = "<w:color w:val=\"" + this.look().color() + "\" />";
        return RUNS.in(paragraph, run -> colored(run.group(), color));
    }

    private static String colored(String run, String color) {
        if (run.contains(RUN_CLOSING)) {
            return XmlRewrite.once(run, RUN_CLOSING, color + RUN_CLOSING);
        }
        int opening = run.indexOf('>') + 1;
        return run.substring(0, opening) + "<w:rPr>" + color + RUN_CLOSING + run.substring(opening);
    }
}
