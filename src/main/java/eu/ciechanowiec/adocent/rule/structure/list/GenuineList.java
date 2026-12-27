package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.document.inline.FootnoteMarkup;
import eu.ciechanowiec.adocent.document.prose.ClauseShape;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import eu.ciechanowiec.adocent.facts.parse.ListMember;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.LinePlace;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.rule.wording.CapitalizedWord;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Formatting and sentence-block checks for actual native fragment-list groups.
 *
 * <p>A group whose items all read as sentences, each opening with a capital and closing with
 * sentence punctuation, is not a set of fragments with defects in each item. After a colon-ended
 * introduction the one defect is that introduction, so the group gets one finding there. Its repair
 * is fragments alone when the items complete the sentence of the introduction. Without
 * any introduction, directly under a heading, such a group is numbered prose and gets none. A
 * final period that belongs to an abbreviation closes no sentence.
 *
 * <p>In a group whose items all open with a capital, an item ending with a colon that introduces a nested
 * list needs no sentence punctuation while an item before the last one closes a sentence. The last item
 * alone is no evidence, since a period also ends a list of fragments.
 *
 * <p>Nested fragment lists share one closing period, whose place {@link FragmentList} decides.
 *
 * <p>An opening capital is kept rather than reported when the document writes the same word with a
 * capital within a sentence elsewhere, or when the item opens with link text, since both mark a name.
 *
 * @param vocabulary exact project names and spellings
 */
record GenuineList(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Pattern SENTENCE_END = Pattern.compile("[.?!](?:`?[\"'\\x{201D}\\x{2019}])?$");

    private static final Pattern FIRST_LETTER = Pattern.compile("\\p{L}");

    private static final Pattern LINK = Pattern.compile("^(?:[a-z][a-z+.-]*://|mailto:|link:|xref:|<<)");

    private static final Pattern WITHIN = Pattern.compile(
        "[\\p{Ll}\\p{N},;](?:[ \\t]+|[ \\t]*\\n[ \\t]*)(\\p{Lu}[\\p{Ll}\\p{M}'\\x{2019}-]+)(?![\\p{L}\\p{M}])"
    );

    @Override
    public RuleId id() {
        return StructureReading.rule("GenuineList");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        ListWording wording = new ListWording(parsed);
        Opening opening = new Opening(new CapitalizedWord(document.language(), this.vocabulary()), named(document));
        ContinuedIntroduction continued = new ContinuedIntroduction(document.language());
        GenuineListMessages messages = new GenuineListMessages(document.language());
        Map<Boolean, List<ListGroup>> bySentences = bySentences(parsed);
        List<ListGroup> fragments = bySentences.getOrDefault(false, List.of());
        return Stream.concat(
            bySentences.getOrDefault(true, List.of()).stream()
                .flatMap(group -> introduction(group, wording, continued, messages)),
            fragments.stream()
                .flatMap(group -> inGroup(new FragmentList(group, fragments), wording, opening, messages))
        ).distinct().toList();
    }

    /**
     * Gives the lists the rule reads, parted by whether their items read as sentences.
     *
     * @param parsed the document whose lists are read
     * @return the sentence lists under {@code true} and the fragment lists under {@code false}
     */
    static Map<Boolean, List<ListGroup>> bySentences(ParsedDocument parsed) {
        ListWording wording = new ListWording(parsed);
        ClauseShape shape = new ClauseShape(parsed.document().language());
        ClosingAbbreviation abbreviation = new ClosingAbbreviation(parsed.document().language());
        return new ListRuns(parsed).all().stream()
            .filter(group -> candidate(group, wording, shape)).filter(group -> !prose(group, wording, abbreviation))
            .collect(Collectors.partitioningBy(group -> sentences(group, wording, abbreviation)));
    }

    private static Set<String> named(Document document) {
        return document.sentences().stream().flatMap(sentence -> WITHIN.matcher(sentence.text()).results())
            .map(match -> match.group(1)).collect(Collectors.toUnmodifiableSet());
    }

    private static List<Paragraph> headers(ListGroup group) {
        return group.items().stream().flatMap(item -> item.item().header().stream()).toList();
    }

    private static boolean ended(Paragraph item, ClosingAbbreviation abbreviation) {
        String text = FootnoteMarkup.blanked(item.text()).strip();
        return SENTENCE_END.matcher(text).find() && !(text.endsWith(".") && abbreviation.closes(text));
    }

    private static boolean prose(ListGroup group, ListWording wording, ClosingAbbreviation abbreviation) {
        boolean top = group.parent().isEmpty() && group.introduction().isEmpty();
        return top && !headers(group).isEmpty() && endings(group, wording, abbreviation);
    }

    private static boolean sentences(ListGroup group, ListWording wording, ClosingAbbreviation abbreviation) {
        return introduced(group, wording) && capitals(group, wording) && endings(group, wording, abbreviation);
    }

    private static boolean endings(ListGroup group, ListWording wording, ClosingAbbreviation abbreviation) {
        List<Paragraph> items = headers(group);
        boolean evidence = capitals(group, wording) && items.stream().limit(Math.max(0, items.size() - 1))
            .anyMatch(item -> ended(item, abbreviation));
        return group.items().stream().filter(member -> !evidence || !introducing(member, wording))
            .flatMap(member -> member.item().header().stream()).allMatch(item -> ended(item, abbreviation));
    }

    private static boolean capitals(ListGroup group, ListWording wording) {
        return headers(group).stream().map(wording::of).allMatch(
            item -> FIRST_LETTER.matcher(item).results().findFirst()
                .filter(letter -> Character.isUpperCase(letter.group().codePointAt(0))).isPresent()
        );
    }

    private static boolean introducing(ListMember member, ListWording wording) {
        return member.item().header().filter(item -> wording.of(item).strip().endsWith(":")).isPresent()
            && wording.nested(member);
    }

    /*
     * Items that complete the sentence of their introduction would be left as fragments by a period
     * ending it, so only the rewriting of the items repairs them.
     */
    private static Stream<Finding> introduction(
        ListGroup group, ListWording wording, ContinuedIntroduction continued, GenuineListMessages messages
    ) {
        String item = headers(group).stream().findFirst().map(wording::of).orElse("");
        return group.introduction().stream().map(
            paragraph -> Finding.at(paragraph, messages.introduction(continued.continues(wording.of(paragraph), item)))
        );
    }

    static boolean introduced(ListGroup group, ListWording wording) {
        return group.introduction().filter(paragraph -> wording.of(paragraph).strip().endsWith(":")).isPresent();
    }

    /*
     * A sub-paragraph that is only a link, under a paragraph ending with a colon, names one entry of
     * a reading list. Such an introduction is often a bold or italic label, whose colon sits inside
     * the closing mark.
     */
    private static boolean links(ListGroup group, ListWording wording) {
        List<Paragraph> items = headers(group);
        return group.parent().flatMap(parent -> parent.item().header())
            .filter(parent -> ListWording.colonEnded(wording.of(parent))).isPresent()
            && !items.isEmpty() && items.stream().allMatch(
                item -> ListWording.linkOnly(FootnoteMarkup.blanked(item.text()).strip())
            );
    }

    static boolean candidate(ListGroup group, ListWording wording, ClauseShape shape) {
        List<Paragraph> items = group.items().stream().flatMap(item -> item.item().header().stream()).toList();
        boolean form = introduced(group, wording) || links(group, wording)
            || items.stream().limit(Math.max(0, items.size() - 1)).anyMatch(
                item -> wording.of(item).strip().endsWith(",")
            )
            || items.stream().allMatch(item -> shape.nominal(wording.of(item)));
        return !items.isEmpty() && form;
    }

    private static Stream<Finding> inGroup(
        FragmentList list, ListWording wording, Opening opening, GenuineListMessages messages
    ) {
        ListGroup group = list.group();
        return IntStream.range(0, group.items().size()).mapToObj(
            index -> {
                ListMember member = group.items().get(index);
                return member.item().header().flatMap(
                    item -> combined(
                        item, Stream.of(
                            index == 0 && !introduced(group, wording) && !links(group, wording)
                                ? Optional.of(messages.colonIntroduction())
                                : Optional.<String>empty(),
                            issue(member, list.closes(index), wording, messages),
                            opening.ordinary(item, wording).map(messages::lowercaseOpening)
                        ).flatMap(Optional::stream).toList(),
                        messages
                    )
                );
            }
        ).flatMap(Optional::stream);
    }

    private static Optional<Finding> combined(Paragraph item, List<String> issues, GenuineListMessages messages) {
        return issues.isEmpty() ? Optional.empty() : Optional.of(Finding.at(item, messages.item(issues)));
    }

    private static Optional<String> issue(
        ListMember member, boolean closing, ListWording wording, GenuineListMessages messages
    ) {
        Paragraph item = member.item().header().orElseThrow();
        if (wording.sentences(item) > 1 || continued(item, wording)) {
            return Optional.of(messages.explanation());
        }
        return punctuation(member, closing, wording, messages);
    }

    private static Optional<String> punctuation(
        ListMember member, boolean closing, ListWording wording, GenuineListMessages messages
    ) {
        String ending = closing ? "." : ",";
        String text = wording.of(member.item().header().orElseThrow()).strip();
        return text.endsWith(ending) || introducing(member, wording)
            ? Optional.empty() : Optional.of(messages.fragment(closing));
    }

    private static boolean continued(Paragraph item, ListWording wording) {
        Set<LinePlace> quoted = wording.quoted();
        return item.continuations().stream()
            .filter(paragraph -> !quoted.contains(LinePlace.opening(paragraph.span())))
            .anyMatch(paragraph -> !wording.of(paragraph).isBlank());
    }

    /**
     * The opening word of an item, read as common only when nothing in the document marks it as a name.
     *
     * @param capital the dictionary reading of an initial capital
     * @param named   the capitalized words the document writes within a sentence
     */
    private record Opening(CapitalizedWord capital, Set<String> named) {

        Optional<String> ordinary(Paragraph item, ListWording wording) {
            return LINK.matcher(item.text().strip()).find() ? Optional.empty()
                : this.capital().ordinary(wording.initial(item)).filter(word -> !this.named().contains(word));
        }
    }
}
