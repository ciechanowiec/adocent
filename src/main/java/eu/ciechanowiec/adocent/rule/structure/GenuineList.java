package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.document.ClauseShape;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ListGroup;
import eu.ciechanowiec.adocent.facts.ListMember;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.CapitalizedWord;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Formatting and bounded clause checks for actual native fragment-list groups.
 *
 * @param vocabulary exact project names and spellings
 */
record GenuineList(Vocabulary vocabulary) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("GenuineList");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        ListWording wording = new ListWording(parsed);
        ClauseShape shape = new ClauseShape(document.language());
        CapitalizedWord capital = new CapitalizedWord(document.language(), this.vocabulary());
        return new ListRuns(parsed).all().stream().filter(group -> candidate(group, wording, shape))
            .flatMap(group -> inGroup(group, wording, shape, capital)).distinct().toList();
    }

    static boolean introduced(ListGroup group, ListWording wording) {
        return group.introduction().filter(paragraph -> wording.of(paragraph).strip().endsWith(":")).isPresent();
    }

    static boolean candidate(ListGroup group, ListWording wording, ClauseShape shape) {
        List<Paragraph> items = group.items().stream().flatMap(item -> item.item().header().stream()).toList();
        boolean form = introduced(group, wording)
            || items.stream().limit(Math.max(0, items.size() - 1)).anyMatch(
                item -> wording.of(item).strip().endsWith(",")
            )
            || items.stream().allMatch(item -> shape.nominal(wording.of(item)));
        return !items.isEmpty() && form;
    }

    private static Stream<Finding> inGroup(
        ListGroup group, ListWording wording, ClauseShape shape, CapitalizedWord capital
    ) {
        return IntStream.range(0, group.items().size()).mapToObj(
            index -> {
                ListMember member = group.items().get(index);
                return member.item().header().flatMap(
                    item -> combined(
                        item, Stream.of(
                            index == 0 && !introduced(group, wording)
                                ? Optional.of("introduce the fragment list with a sentence or phrase ending in a colon")
                                : Optional.<String>empty(),
                            issue(member, index == group.items().size() - 1, wording, shape),
                            capital.ordinary(wording.initial(item)).map(
                                word -> "write the common opening word '" + word + "' in lowercase"
                            )
                        ).flatMap(Optional::stream).toList()
                    )
                );
            }
        ).flatMap(Optional::stream);
    }

    private static Optional<Finding> combined(Paragraph item, List<String> issues) {
        return issues.isEmpty() ? Optional.empty() : Optional.of(
            Finding.at(item, "Genuine list: " + String.join("; ", issues))
        );
    }

    private static Optional<String> issue(ListMember member, boolean last, ListWording wording, ClauseShape shape) {
        Paragraph item = member.item().header().orElseThrow();
        if (shape.finite(wording.of(item)) || wording.sentences(item) > 1 || continued(item, wording)) {
            return Optional.of(
                "use a fragment, or keep the explanation as numbered prose after a period-ended introduction"
            );
        }
        return punctuation(member, last, wording);
    }

    private static Optional<String> punctuation(ListMember member, boolean last, ListWording wording) {
        String ending = last ? "." : ",";
        String text = wording.of(member.item().header().orElseThrow()).strip();
        String role = last ? "final" : "nonfinal";
        return validEnding(text, ending, member, wording) ? Optional.empty()
            : Optional.of("end this " + role + " fragment with '" + ending + "'");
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
}
