package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.document.prose.ClauseShape;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.StructureProseMessage;
import eu.ciechanowiec.adocent.facts.parse.BodyBlock;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.ProseBody;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.ProseLine;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureLine;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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

    private static final Pattern END = Pattern.compile("[.!?][\"')\\]_*]*\\s*$");

    private static final Pattern FIRST_LETTER = Pattern.compile("\\p{L}");

    @Override
    public RuleId id() {
        return StructureReading.rule("NumberedParagraphs");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        String message = WordingCatalog.carried().text(StructureProseMessage.NUMBERED_PROSE, document.language());
        ListWording wording = new ListWording(parsed);
        ClauseShape shape = new ClauseShape(document.language());
        Set<ItemPlace> fragments = new ListRuns(parsed).all().stream()
            .filter(group -> GenuineList.candidate(group, wording, shape))
            .flatMap(group -> group.items().stream()).flatMap(
                member -> member.item().header().stream()
                    .map(paragraph -> new ItemPlace(member.position(), paragraph.span()))
            ).collect(Collectors.toUnmodifiableSet());
        Set<ItemPlace> introductions = new ListRuns(parsed).all().stream()
            .filter(group -> GenuineList.candidate(group, wording, shape)).flatMap(group -> group.parent().stream())
            .flatMap(
                parent -> parent.item().header().stream()
                    .map(paragraph -> new ItemPlace(parent.position(), paragraph.span()))
            ).collect(Collectors.toUnmodifiableSet());
        Stream<Finding> forms = new ListRuns(parsed).all().stream().filter(ListGroup::ordered)
            .flatMap(group -> group.items().stream()).flatMap(
                member -> member.item().header().stream().filter(paragraph -> shape.finite(wording.of(paragraph)))
                    .filter(paragraph -> !fragments.contains(new ItemPlace(member.position(), paragraph.span())))
                    .flatMap(
                        paragraph -> form(
                            paragraph, wording, introductions.contains(
                                new ItemPlace(member.position(), paragraph.span())
                            ) || ListWording.introducesBlock(member) || ListWording.introducesQuotation(member),
                            message
                        ).stream()
                    )
            );
        UnendedParagraph unended = new UnendedParagraph(wording, document.language());
        Stream<Finding> ends = new ListRuns(parsed).all().stream().filter(ListGroup::ordered).flatMap(
            group -> IntStream.range(0, group.items().size()).filter(index -> unended.unended(group, index))
                .mapToObj(index -> group.items().get(index)).flatMap(
                    member -> member.item().header().stream().filter(
                        paragraph -> !fragments.contains(new ItemPlace(member.position(), paragraph.span()))
                    )
                ).map(paragraph -> Finding.at(paragraph, message))
        );
        return Stream.concat(Stream.concat(bodies(parsed, fragments, wording), forms), ends).distinct().toList();
    }

    private static Stream<Finding> bodies(ParsedDocument parsed, Set<ItemPlace> fragments, ListWording wording) {
        List<StructureLine> source = new StructureReading(parsed).lines();
        return parsed.facts().structure().bodies().stream()
            .flatMap(
                body -> new BodyNumbering(
                    new ProseBody(
                        body.blocks().stream().map(
                            block -> new BodyBlock(
                                block.kind(), block.paragraphs().stream().filter(owned -> prose(owned, source))
                                    .filter(
                                        owned -> !fragments.contains(
                                            new ItemPlace(owned.position(), owned.paragraph().span())
                                        )
                                    ).toList()
                            )
                        ).filter(NumberedParagraphs::substantive).toList()
                    ), wording, parsed.document().language()
                ).findings()
            );
    }

    private static boolean substantive(BodyBlock block) {
        return !Set.of("paragraph", "admonition").contains(block.kind()) || !block.paragraphs().isEmpty();
    }

    private static boolean prose(BodyParagraph owned, Collection<StructureLine> source) {
        int from = owned.position() - 1;
        return source.stream().skip(from).limit(owned.lineCount()).anyMatch(line -> new ProseLine(line).prose());
    }

    /*
     * An item opening with a literal or formatted label, such as a code span naming its subject, keeps
     * that label's own spelling, so the capital is read only where the item opens with its own words.
     * Masking the label away and reading the next letter would ask for a capital in mid-sentence.
     */
    private static Optional<Finding> form(
        Paragraph paragraph, ListWording wording, boolean introduction, String message
    ) {
        String text = wording.of(paragraph).strip();
        boolean capital = FIRST_LETTER.matcher(wording.initial(paragraph)).results().findFirst()
            .map(match -> Character.isUpperCase(match.group().codePointAt(0))).orElse(true);
        boolean introducing = introduction && text.endsWith(":");
        boolean ended = END.matcher(text).find() || introducing;
        return capital && ended ? Optional.empty() : Optional.of(
            Finding.at(
                paragraph,
                message
            )
        );
    }

    private record ItemPlace(int position, SourceSpan span) {
    }
}
