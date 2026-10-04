package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.document.ClauseShape;
import eu.ciechanowiec.adocent.facts.BodyParagraph;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ListGroup;
import eu.ciechanowiec.adocent.facts.ListMember;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Direct-body numbering and the observable capitalization/punctuation of numbered prose.
 */
record NumberedParagraphs() implements BuiltInCheck {

    private static final int SEVERAL = 2;

    private static final Pattern END = Pattern.compile("[.!?][\"')\\]_*]*\\s*$");

    private static final Pattern FIRST_LETTER = Pattern.compile("\\p{L}");

    private static final Set<String> PRESENTATIONS = Set.of("table", "image", "listing", "literal");

    @Override
    public RuleId id() {
        return StructureReading.rule("NumberedParagraphs");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        ListWording wording = new ListWording(parsed);
        ClauseShape shape = new ClauseShape(document.language());
        Set<ItemPlace> fragments = new ListRuns(parsed).all().stream()
            .filter(group -> GenuineList.candidate(group, wording, shape))
            .flatMap(group -> group.items().stream()).flatMap(
                member -> member.item().header().stream()
                    .map(paragraph -> new ItemPlace(member.position(), paragraph.span()))
            )
            .collect(Collectors.toUnmodifiableSet());
        Set<ItemPlace> introductions = new ListRuns(parsed).all().stream()
            .filter(group -> GenuineList.candidate(group, wording, shape)).flatMap(group -> group.parent().stream())
            .flatMap(
                parent -> parent.item().header().stream()
                    .map(paragraph -> new ItemPlace(parent.position(), paragraph.span()))
            )
            .collect(Collectors.toUnmodifiableSet());
        Stream<Finding> forms = new ListRuns(parsed).all().stream().filter(ListGroup::ordered)
            .flatMap(group -> group.items().stream()).flatMap(
                member -> member.item().header().stream().filter(paragraph -> shape.finite(wording.of(paragraph)))
                    .filter(paragraph -> !fragments.contains(new ItemPlace(member.position(), paragraph.span())))
                    .flatMap(
                        paragraph -> form(
                            paragraph, wording, introductions.contains(
                                new ItemPlace(member.position(), paragraph.span())
                            ) || introducesBlock(member)
                        ).stream()
                    )
            );
        return Stream.concat(bodies(parsed, fragments, wording), forms).distinct().toList();
    }

    private static boolean introducesBlock(ListMember member) {
        return member.blockKinds().stream().findFirst().filter(PRESENTATIONS::contains).isPresent();
    }

    private static Stream<Finding> bodies(ParsedDocument parsed, Set<ItemPlace> fragments, ListWording wording) {
        List<StructureLine> source = new StructureReading(parsed).lines();
        return parsed.facts().structure().bodies().stream()
            .flatMap(
                body -> numbered(
                    body.paragraphs().stream().filter(owned -> prose(owned, source)).filter(
                        owned -> !fragments.contains(new ItemPlace(owned.position(), owned.paragraph().span()))
                    )
                        .map(BodyParagraph::paragraph).toList(), wording
                )
            );
    }

    private static boolean prose(BodyParagraph owned, Collection<StructureLine> source) {
        int from = owned.position() - 1;
        return source.stream().skip(from).limit(owned.lineCount()).anyMatch(line -> new ProseLine(line).prose());
    }

    private static Stream<Finding> numbered(List<Paragraph> paragraphs, ListWording wording) {
        return IntStream.range(0, paragraphs.size()).filter(_ -> paragraphs.size() >= SEVERAL)
            .filter(index -> paragraphs.get(index).listItem().isEmpty())
            .filter(index -> !introduction(paragraphs, index, wording))
            .mapToObj(
                index -> Finding.at(
                    paragraphs.get(index),
                    ("Plain paragraph in a section body of %d paragraphs, where only one period-ended opening "
                        + "paragraph followed by numbered paragraphs may remain plain").formatted(paragraphs.size())
                )
            );
    }

    private static boolean introduction(List<Paragraph> paragraphs, int index, ListWording wording) {
        return index == 0 && wording.of(paragraphs.getFirst()).strip().endsWith(".")
            && paragraphs.stream().skip(1).allMatch(paragraph -> paragraph.listItem().isPresent());
    }

    /*
     * An item opening with a literal or formatted label, such as a code span naming its subject, keeps
     * that label's own spelling, so the capital is read only where the item opens with its own words.
     * Masking the label away and reading the next letter would ask for a capital in mid-sentence.
     */
    private static Optional<Finding> form(Paragraph paragraph, ListWording wording, boolean introduction) {
        String text = wording.of(paragraph).strip();
        boolean capital = FIRST_LETTER.matcher(wording.initial(paragraph)).results().findFirst()
            .map(match -> Character.isUpperCase(match.group().codePointAt(0))).orElse(true);
        boolean introducing = introduction && text.endsWith(":");
        boolean ended = END.matcher(text).find() || introducing;
        return capital && ended ? Optional.empty() : Optional.of(
            Finding.at(
                paragraph,
                "Numbered prose uses normal sentence capitalization and ends with sentence punctuation"
            )
        );
    }

    private record ItemPlace(int position, SourceSpan span) {
    }
}
