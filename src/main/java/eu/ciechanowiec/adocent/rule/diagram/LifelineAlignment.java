package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.stream.Stream;

/**
 * Keeps lifelines in the columns explicitly associated with their participant names.
 *
 * <p>The first complete pipe-only row supplies one column within each written name's span.
 * Neither a statistical majority nor a centering convention establishes ownership.
 */
record LifelineAlignment() implements BuiltInCheck {

    private static final String MESSAGE = "Lifeline is not aligned with the fixed column its participant keeps";

    @Override
    public RuleId id() {
        return DiagramChecks.rule("LifelineAlignment");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new Diagrams(parsed).all().stream().flatMap(LifelineAlignment::strayed).toList();
    }

    private static Stream<Finding> strayed(DiagramBlock block) {
        List<Integer> columns = new SequenceLifelines(block).columns();
        return columns.isEmpty() ? Stream.empty() : block.lines().stream().skip(1).flatMap(
            line -> line.columnsOf('|').stream().filter(column -> !columns.contains(column))
                .map(column -> line.found(column, MESSAGE))
        );
    }
}
