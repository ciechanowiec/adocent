package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.document.SourceFragment;
import eu.ciechanowiec.adocent.facts.BodyParagraph;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.notation.LegalReferenceGrammar;
import eu.ciechanowiec.adocent.notation.LegalUnit;
import eu.ciechanowiec.adocent.notation.LegalUnitSpan;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.notation.RejectedUnitForm;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Author-written Polish statutory references following the shared catalog grammar.
 *
 * <p>Wording protection preserves quotations, code, source metadata and exact titles. Recognition
 * keeps malformed identifiers intact, so a repair changes their notation rather than their value.
 */
record LegalUnitReference() implements BuiltInCheck {

    private static final Pattern SPACES = Pattern.compile("\\s+");

    @Override
    public RuleId id() {
        return PolishChecks.rule("LegalUnitReference");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        DocumentSource masked = new AuthorWording(parsed).masked();
        List<BodyParagraph> bodies = parsed.facts().structure().references().paragraphs();
        Set<Integer> covered = bodies.stream().flatMapToInt(
            body -> IntStream.range(body.position(), body.position() + body.lineCount())
        ).boxed().collect(Collectors.toUnmodifiableSet());
        Stream<SourceFragment> paragraphs = bodies.stream().map(body -> fragment(masked, body));
        Stream<SourceFragment> lines = IntStream.rangeClosed(1, masked.count()).filter(line -> !covered.contains(line))
            .mapToObj(line -> new SourceFragment(masked, line, 1, 1, masked.at(line).text().length()));
        return Stream.concat(paragraphs, lines).flatMap(LegalUnitReference::on).distinct().toList();
    }

    private static SourceFragment fragment(DocumentSource source, BodyParagraph body) {
        return new SourceFragment(
            source, body.position(), body.paragraph().span().startColumn(), body.lineCount(), body.lastColumn()
        );
    }

    private static Finding found(
        SourceFragment source, MatchResult match, String message, Optional<String> replacement
    ) {
        return new Finding(source.spanOf(match.start(), match.end()), message, replacement);
    }

    private static Stream<Finding> on(SourceFragment line) {
        List<LegalUnitSpan> units = new LegalReferenceGrammar(line.raw()).units();
        Stream<Finding> spelling = units.stream().flatMap(unit -> spelling(line, unit).stream());
        Stream<Finding> phrases = units.stream().flatMap(unit -> phrases(line, unit));
        Stream<Finding> order = IntStream.range(1, units.size())
            .mapToObj(at -> order(line, units.get(at - 1), units.get(at))).flatMap(Optional::stream);
        return Stream.concat(spelling, Stream.concat(phrases, order));
    }

    private static Optional<Finding> spelling(SourceFragment line, LegalUnitSpan unit) {
        MatchResult match = unit.match();
        if (!unit.validDesignations()) {
            return Optional.of(
                found(
                    line, match, "'%s' needs a designation in the form '%s %s'".formatted(
                        match.group(), unit.unit().keyword(), PolishLegalNotation.designationExample(
                            unit.unit().designation()
                        )
                    ), Optional.empty()
                )
            );
        }
        String canonical = canonical(line.raw(), unit);
        return canonical.equals(SPACES.matcher(match.group()).replaceAll(" ")) ? Optional.empty()
            : Optional.of(
                found(
                    line, match, "Write '%s' instead of '%s'".formatted(canonical, match.group()), Optional.of(
                        canonical
                    )
                )
            );
    }

    private static String canonical(String text, LegalUnitSpan unit) {
        String canonical = SPACES.matcher(unit.canonical()).replaceAll(" ");
        String prefix = text.substring(0, unit.match().start());
        boolean opening = prefix.isBlank() || prefix.stripTrailing().matches("(?s).*[.!?]")
            || prefix.matches("[=*.\\s]*");
        boolean capital = opening && unit.unit().rejected().stream().anyMatch(
            form -> "mid-sentence".equals(form.context()) && form.form().equals(unit.match().group("label"))
        );
        String labelled = capital ? unit.match().group("label") + canonical.substring(unit.unit().keyword().length())
            : canonical;
        return enclosing(text, unit) ? labelled + ")" : labelled;
    }

    private static boolean enclosing(String text, LegalUnitSpan unit) {
        String designation = unit.match().group("designation");
        String prefix = text.substring(0, unit.match().start());
        return designation.endsWith(")") && !designation.matches(".*[0-9]\\([0-9]+\\)$")
            && prefix.lastIndexOf('(') > prefix.lastIndexOf(')');
    }

    private static Stream<Finding> phrases(SourceFragment line, LegalUnitSpan unit) {
        return PolishLegalNotation.rejectedPhrases().stream().flatMap(
            form -> Pattern.compile("\\G\\s+(?<phrase>" + Pattern.quote(form.form()) + ")")
                .matcher(line.raw()).region(unit.match().end(), line.raw().length()).results()
                .map(match -> phrase(line, match, form))
        );
    }

    private static Finding phrase(SourceFragment line, MatchResult match, RejectedUnitForm form) {
        return found(line, match, "Replace '%s' with %s".formatted(form.form(), form.canonical()), Optional.empty());
    }

    private static Optional<Finding> order(SourceFragment line, LegalUnitSpan before, LegalUnitSpan after) {
        boolean adjacent = line.raw().substring(before.match().end(), after.match().start()).isBlank();
        if (!adjacent || before.unit().order() < after.unit().order()) {
            return Optional.empty();
        }
        String hierarchy = PolishLegalNotation.units().stream().map(LegalUnit::keyword).collect(
            Collectors.joining(" ")
        );
        return Optional.of(
            found(
                line, after.match(), "Write legal units once each in this order: '" + hierarchy + "'", Optional.empty()
            )
        );
    }
}
