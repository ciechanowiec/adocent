package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.document.ClauseShape;
import eu.ciechanowiec.adocent.document.FootnoteMarkup;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ListGroup;
import eu.ciechanowiec.adocent.facts.ListMember;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.StructureProseMessage;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.CapitalizedWord;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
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
        ClauseShape shape = new ClauseShape(document.language());
        Opening opening = new Opening(new CapitalizedWord(document.language(), this.vocabulary()), named(document));
        ClosingAbbreviation abbreviation = new ClosingAbbreviation(document.language());
        ContinuedIntroduction continued = new ContinuedIntroduction(document.language());
        Language language = document.language();
        return new ListRuns(parsed).all().stream().filter(group -> candidate(group, wording, shape))
            .filter(group -> !prose(group, abbreviation))
            .flatMap(
                group -> sentences(group, wording, abbreviation) ? introduction(group, wording, continued, language)
                    : inGroup(group, wording, opening, language)
            ).distinct().toList();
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

    private static boolean prose(ListGroup group, ClosingAbbreviation abbreviation) {
        List<Paragraph> items = headers(group);
        boolean top = group.parent().isEmpty() && group.introduction().isEmpty();
        return top && !items.isEmpty() && items.stream().allMatch(item -> ended(item, abbreviation));
    }

    private static boolean sentences(ListGroup group, ListWording wording, ClosingAbbreviation abbreviation) {
        List<Paragraph> items = headers(group);
        return introduced(group, wording) && !items.isEmpty() && items.stream().allMatch(
            item -> ended(item, abbreviation) && FIRST_LETTER.matcher(wording.of(item)).results().findFirst()
                .filter(letter -> Character.isUpperCase(letter.group().codePointAt(0))).isPresent()
        );
    }

    /*
     * Items that complete the sentence of their introduction would be left as fragments by a period
     * ending it, so only the rewriting of the items repairs them.
     */
    private static Stream<Finding> introduction(
        ListGroup group, ListWording wording, ContinuedIntroduction continued, Language language
    ) {
        String item = headers(group).stream().findFirst().map(wording::of).orElse("");
        return group.introduction().stream().map(
            paragraph -> Finding.at(
                paragraph, WordingCatalog.carried().text(
                    continued.continues(wording.of(paragraph), item) ? StructureProseMessage.COMPLETE_INTRODUCTION
                        : StructureProseMessage.END_INTRODUCTION,
                    language
                )
            )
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

    private static Stream<Finding> inGroup(ListGroup group, ListWording wording, Opening opening, Language language) {
        WordingCatalog said = WordingCatalog.carried();
        return IntStream.range(0, group.items().size()).mapToObj(
            index -> {
                ListMember member = group.items().get(index);
                return member.item().header().flatMap(
                    item -> combined(
                        item, Stream.of(
                            index == 0 && !introduced(group, wording) && !links(group, wording)
                                ? Optional.of(said.text(StructureProseMessage.COLON_INTRODUCTION, language))
                                : Optional.<String>empty(),
                            issue(member, index == group.items().size() - 1, wording)
                                .map(problem -> said.text(problem, language)),
                            opening.ordinary(item, wording).map(
                                word -> said.formatted(StructureProseMessage.LOWERCASE_OPENING, language, word)
                            )
                        ).flatMap(Optional::stream).toList(),
                        language
                    )
                );
            }
        ).flatMap(Optional::stream);
    }

    private static Optional<Finding> combined(Paragraph item, List<String> issues, Language language) {
        return issues.isEmpty() ? Optional.empty() : Optional.of(
            Finding.at(
                item,
                WordingCatalog.carried()
                    .formatted(StructureProseMessage.GENUINE_LIST, language, String.join("; ", issues))
            )
        );
    }

    private static Optional<StructureProseMessage> issue(ListMember member, boolean last, ListWording wording) {
        Paragraph item = member.item().header().orElseThrow();
        if (wording.sentences(item) > 1 || continued(item, wording)) {
            return Optional.of(StructureProseMessage.EXPLANATION);
        }
        return punctuation(member, last, wording);
    }

    private static Optional<StructureProseMessage> punctuation(ListMember member, boolean last, ListWording wording) {
        String ending = last ? "." : ",";
        String text = wording.of(member.item().header().orElseThrow()).strip();
        StructureProseMessage repair = last ? StructureProseMessage.FINAL_FRAGMENT
            : StructureProseMessage.NONFINAL_FRAGMENT;
        return validEnding(text, ending, member, wording) ? Optional.empty() : Optional.of(repair);
    }

    private static boolean continued(Paragraph item, ListWording wording) {
        Set<LinePlace> quoted = wording.quoted();
        return item.continuations().stream()
            .filter(paragraph -> !quoted.contains(LinePlace.opening(paragraph.span())))
            .anyMatch(paragraph -> !wording.of(paragraph).isBlank());
    }

    private static boolean validEnding(String text, String ending, ListMember member, ListWording wording) {
        boolean nested = text.endsWith(":") && wording.nested(member);
        return text.endsWith(ending) || nested;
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
