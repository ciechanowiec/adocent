package eu.ciechanowiec.adocent.convert.docx.numbering;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Every ordered list of a converted DOCX, pointed at the one definition that numbers them all.
 *
 * <p>Each list keeps whatever restarts it declares of its own, so two lists that follow one another
 * still each begin at the first marker of their level rather than one continuing the other.
 *
 * <p>A part that already carries the definition has it written over rather than left alone, so that a
 * document converted by an older adocent and converted again by a newer one is renumbered by the
 * ladder the newer one draws.
 */
record UnifiedOrderedLists() implements PartTransform {

    private static final XmlRewrite NUMS = new XmlRewrite("<w:num w:numId=\"\\d+\">.*?</w:num>");

    private static final Pattern ABSTRACTS
        = Pattern.compile("<w:abstractNum w:abstractNumId=\"(\\d+)\">(.*?)</w:abstractNum>", Pattern.DOTALL);

    private static final Pattern FIRST_LEVEL
        = Pattern.compile("<w:lvl w:ilvl=\"0\">(.*?)</w:lvl>", Pattern.DOTALL);

    private static final Pattern ORDERED_FORMAT = Pattern.compile(
        "<w:numFmt w:val=\"(decimal|decimalZero|lowerLetter|lowerRoman|upperLetter|upperRoman)\""
    );

    private static final Pattern HEADING_BOUND = Pattern.compile("<w:pStyle w:val=\"Heading\\d+\"");

    private static final Pattern POINTER = Pattern.compile("<w:abstractNumId w:val=\"(\\d+)\" />");

    private static final String CLOSING = "</w:abstractNum>";

    private static final String POINTED
        = "<w:abstractNumId w:val=\"" + OrderedLevels.ABSTRACT_ID + "\" />";

    private static final String MARKER = "<w:nsid w:val=\"" + OrderedLevels.NSID + "\" />";

    @Override
    public String applied(String xml) {
        if (xml.contains(MARKER)) {
            return rewritten(xml);
        }
        Set<String> ordered = ordered(xml);
        return NUMS.in(injected(xml), number -> pointed(number.group(), ordered));
    }

    private static String rewritten(String xml) {
        int opened = xml.indexOf("<w:abstractNum w:abstractNumId=\"" + OrderedLevels.ABSTRACT_ID + "\">");
        int closed = opened < 0 ? -1 : xml.indexOf(CLOSING, opened);
        if (closed < 0) {
            return xml;
        }
        return xml.substring(0, opened) + OrderedLevels.definition()
            + xml.substring(closed + CLOSING.length());
    }

    private static String injected(String xml) {
        int first = xml.indexOf("<w:abstractNum ");
        if (first < 0) {
            return NumberingPart.opening(xml, OrderedLevels.definition());
        }
        return xml.substring(0, first) + OrderedLevels.definition() + xml.substring(first);
    }

    /*
     * A definition numbers an ordered list when its first level counts rather than marks, and when it
     * is not the definition the headings are numbered by.
     */
    private static Set<String> ordered(String xml) {
        return ABSTRACTS.matcher(xml)
            .results()
            .filter(UnifiedOrderedLists::counts)
            .map(abstracts -> abstracts.group(1))
            .collect(Collectors.toUnmodifiableSet());
    }

    private static boolean counts(MatchResult definition) {
        String body = definition.group(2);
        return FIRST_LEVEL.matcher(body)
            .results()
            .findFirst()
            .filter(level -> ORDERED_FORMAT.matcher(level.group(1)).find())
            .isPresent()
            && !HEADING_BOUND.matcher(body).find();
    }

    private static String pointed(String number, Set<String> ordered) {
        return POINTER.matcher(number)
            .results()
            .findFirst()
            .filter(pointer -> ordered.contains(pointer.group(1)))
            .map(pointer -> XmlRewrite.once(number, pointer.group(), POINTED))
            .orElse(number);
    }
}
