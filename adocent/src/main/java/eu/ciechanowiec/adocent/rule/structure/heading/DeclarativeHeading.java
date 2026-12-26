package eu.ciechanowiec.adocent.rule.structure.heading;

import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.Heading;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a question, a subordinate clause or an unambiguous bounded copular clause in a real heading.
 *
 * <p>A heading states the topic of its section outright as a noun phrase.
 * A question withholds the very information the heading exists to give and reads as a teaser in a
 * table of contents, so the material the question gestures at belongs in the body instead.
 *
 * @param vocabulary the exact names declared by the project
 */
record DeclarativeHeading(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Pattern ASKED = Pattern.compile("(\\?)\\s*$");

    @Override
    public RuleId id() {
        return StructureReading.rule("DeclarativeHeading");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        Language language = document.language();
        HeadingClause clause = new HeadingClause(language, this.vocabulary());
        return new StructureReading(parsed).actualHeadings().stream()
            .map(
                heading -> finding(heading, language).or(
                    () -> clause.subordinate(heading.wording())
                        .map(opening -> subordinate(heading, opening, language))
                ).or(
                    () -> clause.predicate(heading.wording())
                        .map(offset -> statement(heading, offset, language))
                )
            ).flatMap(Optional::stream)
            .toList();
    }

    private static Finding statement(Heading heading, int offset, Language language) {
        int column = heading.column() + offset;
        return new Finding(
            heading.line().span(column, column),
            WordingCatalog.carried().text(StructureHeadingMessage.FINITE_CLAUSE, language), Optional.empty()
        );
    }

    private static Finding subordinate(Heading heading, MatchResult opening, Language language) {
        int column = heading.column() + opening.start(1);
        return new Finding(
            heading.line().span(column, column + opening.group(1).length() - 1),
            WordingCatalog.carried()
                .formatted(StructureHeadingMessage.SUBORDINATE_CLAUSE, language, opening.group(1)),
            Optional.empty()
        );
    }

    private static Optional<Finding> finding(Heading heading, Language language) {
        Matcher asked = ASKED.matcher(HeadingClause.unformatted(heading.wording()));
        return Stream.of(asked)
            .filter(Matcher::find)
            .map(found -> at(heading, found.start(1), language))
            .findFirst();
    }

    private static Finding at(Heading heading, int offset, Language language) {
        int column = heading.column() + offset;
        return new Finding(
            heading.line().span(column, column),
            WordingCatalog.carried().text(StructureHeadingMessage.QUESTION, language),
            Optional.empty()
        );
    }
}
