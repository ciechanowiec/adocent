package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.document.inline.FootnoteMarkup;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import eu.ciechanowiec.adocent.facts.parse.ListMember;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * A numbered paragraph whose last sentence lacks its final punctuation.
 *
 * <p>A numbered paragraph is made of whole sentences, so its last sentence ends with a period, a
 * question mark or an exclamation mark, optionally followed by a closing quotation mark. The
 * numbering hides the paragraph end from the grammar check, so the missing mark is read here. Only a
 * paragraph that reads as prose is reported: one of at least four words, which neither ends with a
 * colon that introduces what follows, nor continues an enumeration with a comma, a semicolon or a
 * final conjunction, nor is only a link, a link after a short label, or a bold or italic label. Its
 * last line doesn't follow a hard line break, which a parsed paragraph keeps as {@code " + "}, and it
 * has no attached block or nested list, whose introduction ends otherwise. The paragraph before it in
 * the same list doesn't end with a colon, which would make it an item of an enumeration.
 *
 * <p>The native list holds the siblings of the same section and level. At least half of them end
 * with sentence punctuation or a colon, so the list reads as prose rather than as a list of labels.
 * A period that belongs to an abbreviation closes no sentence and doesn't count.
 *
 * <p>An item ending with a link ends with what the link shows. The caret that opens a link in a new
 * window is not shown, so a period before it, as in {@code [The guide.^]}, ends the item. A period
 * inside a bare address belongs to the address and ends nothing.
 *
 * @param wording      the author wording of the items
 * @param abbreviation the abbreviations whose period closes no sentence
 */
record UnendedParagraph(ListWording wording, ClosingAbbreviation abbreviation) {

    private static final Pattern CLOSED = Pattern.compile("[.?!:][\"'`\\x{201D}\\x{2019}\\x{00BB})\\]_*]*$");

    private static final Pattern WORD = Pattern.compile("\\p{L}[\\p{L}\\p{M}'\\x{2019}-]*");

    private static final Pattern LABEL = Pattern.compile("^([*_]{1,2})[^*_\\n]+\\1$");

    private static final Pattern LABELED_LINK = Pattern.compile("^[*_]{0,2}([^:\\n]+):[*_]{0,2}\\s+(.+)$");

    private static final Pattern NEW_WINDOW = Pattern.compile(
        "(?:https?|ftp|mailto|link):[^\\s\\[]+\\[[^]\\n]*(\\^)]$"
    );

    private static final Pattern BREAK = Pattern.compile("[ \\t]\\+(?:[ \\t]*\\n|[ \\t])");

    private static final int LABEL_WORDS = 4;

    private static final int MINIMUM_WORDS = 4;

    private static final Set<String> CONJUNCTIONS = Set.of("and", "or", "lub", "oraz", "albo", "i");

    /**
     * Reads the items with the abbreviations of the document language.
     *
     * @param wording  the author wording of the items
     * @param language the document language, whose abbreviations close no sentence with their period
     */
    UnendedParagraph(ListWording wording, Language language) {
        this(wording, new ClosingAbbreviation(language));
    }

    /**
     * Says whether the item at the given index of a numbered list ends without sentence punctuation.
     *
     * @param group the native list holding the item and its siblings
     * @param index the index of the item in the list
     * @return whether the item is a prose paragraph that lacks its final punctuation
     */
    boolean unended(ListGroup group, int index) {
        ListMember member = group.items().get(index);
        boolean prose = member.item().header().filter(paragraph -> this.prose(paragraph, member)).isPresent();
        return prose && !this.afterColon(group, index) && this.amongSentences(group, index);
    }

    private boolean prose(Paragraph paragraph, ListMember member) {
        String raw = raw(paragraph);
        String text = this.wording().of(paragraph).strip();
        List<String> words = WORD.matcher(text).results().map(MatchResult::group).toList();
        boolean fragment = CLOSED.matcher(raw).find() || enumerating(text, words) || label(raw);
        return !fragment && words.size() >= MINIMUM_WORDS && this.standalone(raw, member);
    }

    private boolean standalone(String raw, ListMember member) {
        boolean held = BREAK.matcher(raw).find() || member.attached() || this.wording().nested(member);
        return !held;
    }

    private static boolean enumerating(String text, List<String> words) {
        boolean conjunction = !words.isEmpty() && text.endsWith(words.getLast())
            && CONJUNCTIONS.contains(words.getLast().toLowerCase(Locale.ROOT));
        return text.endsWith(",") || text.endsWith(";") || conjunction;
    }

    private boolean afterColon(ListGroup group, int index) {
        return index > 0 && group.items().get(index - 1).item().header()
            .filter(paragraph -> ListWording.colonEnded(raw(paragraph))).isPresent();
    }

    private boolean amongSentences(ListGroup group, int index) {
        List<Paragraph> siblings = IntStream.range(0, group.items().size()).filter(other -> other != index)
            .mapToObj(other -> group.items().get(other).item().header()).flatMap(Optional::stream)
            .toList();
        long closed = siblings.stream().filter(this::closed).count();
        return !siblings.isEmpty() && closed * 2 >= siblings.size();
    }

    private boolean closed(Paragraph paragraph) {
        String raw = raw(paragraph);
        return CLOSED.matcher(raw).find() && !(raw.endsWith(".") && this.abbreviation().closes(raw));
    }

    private static boolean label(String raw) {
        boolean labeled = LABELED_LINK.matcher(raw).results().findFirst().filter(
            match -> WORD.matcher(match.group(1)).results().count() <= LABEL_WORDS
                && ListWording.linkOnly(match.group(2))
        ).isPresent();
        return ListWording.linkOnly(raw) || labeled || LABEL.matcher(raw).matches();
    }

    private static String raw(Paragraph paragraph) {
        String raw = FootnoteMarkup.blanked(paragraph.text()).strip();
        Matcher link = NEW_WINDOW.matcher(raw);
        return link.find() ? raw.substring(0, link.start(1)) + raw.substring(link.end(1)) : raw;
    }
}
