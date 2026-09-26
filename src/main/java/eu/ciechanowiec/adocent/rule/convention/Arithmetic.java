package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Objects to a calculation written out in full whose stated result its written operands do not give.
 *
 * <p>The rule reads only what the document itself writes on one line: plain numbers in the notation
 * of its language, operators, parentheses and an equals sign. It infers no calculation from wording,
 * reads no units or currencies inside a calculation, and judges no rounding rule: a result written to
 * some decimal places holds when it is either of the two numbers with those places that bracket the
 * exact value. A result a word follows is not compared, because the word may be a unit or a scale
 * that changes its magnitude. Whether the operands themselves are true is not its question.
 *
 * <p>It reads the author-written wording, so code, verbatim, passthrough and mathematical blocks,
 * macros, quotations and the product's bibliography records are never read. Neither are the
 * entries of an AsciiDoc bibliography list nor a line whose source begins with a space, as an
 * indented literal paragraph does.
 */
record Arithmetic() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return ConventionChecks.rule("Arithmetic");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        NumberNotation notation = document.language() == Language.POLISH ? NumberNotation.POLISH
            : NumberNotation.ENGLISH;
        DocumentSource masked = new AuthorWording(parsed).masked();
        CalculationLines lines = new CalculationLines(masked, document.source());
        return IntStream.rangeClosed(1, masked.count())
            .boxed()
            .flatMap(
                number -> lines.edges(number).stream()
                    .flatMap(edges -> found(masked.at(number), new CalculationReading(edges, notation)))
            )
            .toList();
    }

    private static Stream<Finding> found(SourceLine line, CalculationReading reading) {
        return reading.calculations().stream().flatMap(
            calculation -> calculation.failure(reading.notation().separator())
                .filter(_ -> !reading.holdsOtherwise(calculation))
                .map(
                    message -> new Finding(
                        new SourceSpan(
                            line.path(), line.number(), calculation.start() + 1, line.number(), calculation.end()
                        ),
                        message, Optional.empty()
                    )
                ).stream()
        );
    }
}
