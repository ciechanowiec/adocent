package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.box.BoxLook;
import eu.ciechanowiec.adocent.convert.docx.wordml.ParagraphProperties;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Page breaks and thematic breaks, carried through the DOCX writer as private bookmarks and written back as
 * the breaks a word processor draws itself.
 *
 * <p>The DocBook renderer writes a page break and a thematic break as processing instructions, each
 * in a paragraph of its own, and the DOCX writer drops a processing instruction without a trace. Each
 * of them is therefore written into the intermediate as a bookmark the writer carries through, named
 * for the kind of break it stands for, and the paragraph holding the bookmark is rewritten in the
 * written document. A page break becomes a break of the page in a paragraph too low to be seen. A
 * thematic break becomes an empty paragraph ruled along its foot in the colour of the other quiet
 * lines of the document. Either keeps the style and the list membership of the paragraph it replaces,
 * so that a break written in a list item stands at the text column of the item.
 *
 * @param prefix the collision-free stem every bookmark of a break is named from
 */
record MarkedBreaks(String prefix) implements PartTransform {

    private static final String PREFIX = "adocentbreak";

    private static final String PAGE = "page";

    private static final String RULE = "rule";

    /*
     * A break as the DocBook renderer writes it, naming its kind in the processing instruction.
     */
    private static final Pattern BREAKS = Pattern.compile("<simpara><\\?asciidoc-(pagebreak|hr)\\?></simpara>");

    private static final String PAGE_INSTRUCTION = "pagebreak";

    private static final String PAGE_TAIL = "<w:spacing w:before=\"0\" w:after=\"0\" w:line=\"20\""
        + " w:lineRule=\"exact\" /></w:pPr><w:r><w:br w:type=\"page\" /></w:r></w:p>";

    private static final String RULE_TAIL = "<w:pBdr><w:bottom w:val=\"single\" w:sz=\"6\" w:space=\"1\""
        + " w:color=\"" + BoxLook.QUIET_LINE + "\" /></w:pBdr><w:spacing w:before=\"0\" w:after=\"240\" w:line=\"120\""
        + " w:lineRule=\"exact\" /></w:pPr></w:p>";

    /*
     * The properties of the marking paragraph a break keeps, which are the ones a word processor reads
     * before the border and the spacing written after them.
     */
    private static final Pattern KEPT = Pattern.compile(
        "(?U)<w:pStyle\\b[^>]*/>|<w:numPr>.*?</w:numPr>", Pattern.DOTALL
    );

    /**
     * Chooses a stem for the bookmarks that the document does not already say.
     *
     * @param docbook the intermediate the breaks are to be marked in
     * @return the breaks of that document, not yet marked
     */
    static MarkedBreaks of(String docbook) {
        return new MarkedBreaks(DocbookMarkers.unsaid(docbook, PREFIX));
    }

    /**
     * Writes every break of the intermediate as a paragraph holding a bookmark named for its kind.
     *
     * @param docbook the intermediate the DOCX writer is to read
     * @return the intermediate with every break marked
     */
    String marked(String docbook) {
        AtomicInteger counted = new AtomicInteger();
        return BREAKS.matcher(docbook).replaceAll(
            found -> Matcher.quoteReplacement(
                DocbookMarkers.paragraph(
                    this.prefix() + (PAGE_INSTRUCTION.equals(found.group(1)) ? PAGE : RULE) + counted.getAndIncrement()
                )
            )
        );
    }

    @Override
    public String applied(String xml) {
        if (!xml.contains(this.prefix())) {
            return xml;
        }
        Pattern marker = Pattern.compile(
            "(?U)<w:p\\b[^>]*(?<!/)>(?:(?!</w:p>).)*?w:name=\"" + Pattern.quote(this.prefix()) + "(" + PAGE + "|" + RULE
                + ")\\d+\"(?:(?!</w:p>).)*?</w:p>", Pattern.DOTALL
        );
        return marker.matcher(xml).replaceAll(MarkedBreaks::written);
    }

    private static String written(MatchResult marker) {
        String kept = ParagraphProperties.in(marker.group()).map(
            properties -> KEPT.matcher(properties).results().map(MatchResult::group).collect(Collectors.joining())
        ).orElse("");
        return Matcher.quoteReplacement(
            "<w:p><w:pPr>" + kept + (PAGE.equals(marker.group(1)) ? PAGE_TAIL : RULE_TAIL)
        );
    }
}
