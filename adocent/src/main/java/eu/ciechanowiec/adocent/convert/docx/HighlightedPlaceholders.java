package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordRun;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every placeholder of a converted DOCX, highlighted the way the other renderings highlight it.
 *
 * <p>A marked fragment reaches the converter as a role on an emphasis, and the converter keeps the
 * emphasis and drops the role, so a placeholder arrives italic and unhighlighted. A placeholder of
 * this project has one unmistakable shape, which is an italic run saying nothing but a bracketed
 * phrase, and such a run is given the highlight a word processor knows natively.
 *
 * <p>One layer of italics is taken off with it, which is the layer the mark itself became. A source
 * that deliberately marks something already italic arrives with two layers, and one of them survives.
 */
record HighlightedPlaceholders() implements PartTransform {

    private static final XmlRewrite RUNS = new XmlRewrite(WordRun.runs().pattern());

    private static final Pattern PLACEHOLDER = Pattern.compile("\\[[^\\[\\]\\r\\n]+]");

    private static final Pattern ITALIC = Pattern.compile("<w:i(?:\\s[^>]*)?\\s*/>");

    private static final Pattern ITALIC_COMPLEX = Pattern.compile("<w:iCs(?:\\s[^>]*)?\\s*/>");

    private static final String HIGHLIGHT = "<w:highlight w:val=\"yellow\" />";

    private static final String SLANTED = "<w:i";

    private static final String CLOSING = "</w:rPr>";

    @Override
    public String applied(String xml) {
        return RUNS.in(xml, run -> highlighted(run.group()));
    }

    private static String highlighted(String run) {
        if (
            !PLACEHOLDER.matcher(WordRun.text(run)).matches() || !run.contains(SLANTED)
                || run.contains(HIGHLIGHT)
        ) {
            return run;
        }
        return marked(dropped(ITALIC_COMPLEX, dropped(ITALIC, run)));
    }

    /*
     * The highlight belongs among the properties of the run, which a run either already declares or
     * does not declare at all.
     */
    private static String marked(String run) {
        int closed = run.indexOf(CLOSING);
        if (closed >= 0) {
            return run.substring(0, closed) + HIGHLIGHT + run.substring(closed);
        }
        int opened = run.indexOf('>') + 1;
        return run.substring(0, opened) + "<w:rPr>" + HIGHLIGHT + CLOSING + run.substring(opened);
    }

    private static String dropped(Pattern property, String run) {
        Matcher declared = property.matcher(run);
        return declared.find() ? XmlRewrite.once(run, declared.group(), "") : run;
    }
}
