package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.document.AnchorText;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * The references and their adjacent qualifiers inside one paragraph or table cell.
 *
 * @param written  the original text, with line breaks preserved
 * @param titles   the labels the section anchors display
 * @param sections the explicitly anchored section identifiers
 */
record SectionReferenceText(String written, AnchorText titles, Set<String> sections) {

    private static final Pattern REFERENCE = Pattern.compile(
        "(?<![\\w\\\\])xref:#([\\p{Alnum}_-]+)\\[([^]\\n]*)]"
    );

    private static final Pattern LITERAL = Pattern.compile("`+[^`]*`+|\\+{3}.*?\\+{3}|\\+[^+\\n]+\\+");

    private static final Pattern SEPARATOR = Pattern.compile(
        "(?i)\\s*(?:,\\s*(?:(?:and|or)\\s+)?|(?:and|or)\\s+)"
    );

    private static final Pattern NAVIGATION = Pattern.compile("(?i)[\\s,;:.()]*(?:(?:and|or)[\\s,;:.()]*)*");

    private static final String SINGULAR = "section|chapter|appendix";

    private static final String PLURAL = "sections|chapters|appendices";

    private static final String IDENTIFIER = "(?:[0-9]+(?:\\.[0-9]+)*|[a-z]|[ivxlcdm]+)";

    private static final Pattern IDENTIFIED = Pattern.compile(
        "(?i)^(?:(?:section|chapter)\\s+" + IDENTIFIER + "\\b|appendix(?:\\s+"
            + IDENTIFIER + "\\b|\\s*[:.-]|$))"
    );

    /**
     * Keeps the target set immutable for the lifetime of this reading.
     */
    SectionReferenceText {
        sections = Set.copyOf(sections);
    }

    /**
     * Gives references whose wording omits or repeats its qualifier.
     *
     * @return source matches, each preserving its original offset
     */
    List<MatchResult> defects() {
        String masked = LITERAL.matcher(this.written()).replaceAll(match -> "#".repeat(match.group().length()));
        List<MatchResult> references = REFERENCE.matcher(masked).results().toList();
        String navigation = REFERENCE.matcher(masked).replaceAll("");
        if (NAVIGATION.matcher(navigation).matches()) {
            return List.of();
        }
        List<MatchResult> defects = new ArrayList<>();
        int first = 0;
        while (first < references.size()) {
            int last = last(masked, references, first);
            defects.addAll(this.inGroup(masked, references.subList(first, last + 1)));
            first = last + 1;
        }
        return List.copyOf(defects);
    }

    private List<MatchResult> inGroup(String text, List<MatchResult> group) {
        boolean sharedBefore = group.size() > 1 && before(text, group.getFirst().start(), PLURAL);
        boolean sharedAfter = group.size() > 1 && after(text, group.getLast().end(), PLURAL);
        return group.stream()
            .filter(reference -> reference.group(2).isEmpty())
            .filter(reference -> this.sections().contains(reference.group(1)))
            .filter(reference -> this.defective(text, reference, sharedBefore, sharedAfter))
            .toList();
    }

    private boolean defective(String text, MatchResult reference, boolean sharedBefore, boolean sharedAfter) {
        boolean preceding = sharedBefore || before(text, reference.start(), SINGULAR);
        boolean following = sharedAfter || after(text, reference.end(), SINGULAR);
        boolean identified = this.titles().at(reference.group(1))
            .map(SectionReferenceText::plain)
            .map(title -> IDENTIFIED.matcher(title.strip()).find())
            .orElse(false);
        return invalid(preceding, following, identified);
    }

    private static boolean invalid(boolean preceding, boolean following, boolean identified) {
        boolean duplicated = preceding && following;
        boolean missing = !preceding && !following && !identified;
        return duplicated || missing;
    }

    private static int last(String text, List<MatchResult> references, int first) {
        int last = first;
        while (
            last + 1 < references.size()
                && SEPARATOR.matcher(text.substring(references.get(last).end(), references.get(last + 1).start()))
                    .matches()
        ) {
            last += 1;
        }
        return last;
    }

    private static boolean before(String text, int offset, String words) {
        return Pattern.compile("(?i)\\b(?:" + words + ")\\s+$")
            .matcher(plain(text.substring(0, offset))).find();
    }

    private static boolean after(String text, int offset, String words) {
        return Pattern.compile("(?i)^\\s+(?:" + words + ")\\b")
            .matcher(plain(text.substring(offset))).find();
    }

    private static String plain(String text) {
        return text.replace("*", "").replace("_", "");
    }
}
