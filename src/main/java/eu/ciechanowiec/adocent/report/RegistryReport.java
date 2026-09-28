package eu.ciechanowiec.adocent.report;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What a listing of the effective registry shows the person who asked for it.
 *
 * <p>The rules are grouped the way their IDs already group them, so a reader looking for what a group
 * of rules does reads one block rather than a filtered array. The order within a group is the order
 * the run wrote them, which is the order of the rule ID.
 *
 * <p>What a rule is for, what it rejects, and the settings it was resolved with are left out. They are
 * in the answer the same command writes as JSON, and a listing carrying them would stop being a
 * listing.
 *
 * @param rules   the rules of the effective registry, in the order the run wrote them
 * @param elapsed how long the run took
 */
public record RegistryReport(List<ReportedRule> rules, Elapsed elapsed) {

    private static final String INDENT = "  ";

    private static final String BREAK = "\n";

    private static final String NOTHING = "";

    private static final String RULE = "rule";

    /**
     * Copies the rules so that a listing states the rules it was written from.
     */
    public RegistryReport {
        rules = rules.stream().filter(ReportedRule::runs).toList();
    }

    @Override
    public List<ReportedRule> rules() {
        return List.copyOf(this.rules);
    }

    /**
     * Writes the listing.
     *
     * @param decoration how the stream the listing goes to is written
     * @return the whole listing, without a line break at its end
     */
    public String text(Decoration decoration) {
        Stream<String> groups = this.grouped().entrySet().stream()
            .flatMap(group -> written(decoration, group));
        return Stream.concat(groups, this.summary(decoration)).collect(Collectors.joining(BREAK));
    }

    /*
     * Each group is laid out against its own widest rule ID rather than against the widest in the
     * whole registry. The registry holds one upstream rule whose ID is longer than a terminal is
     * wide, and a single column measured against it would push every language of every other rule
     * off the screen.
     */
    private static Stream<String> written(
        Decoration decoration, Map.Entry<String, List<ReportedRule>> group
    ) {
        Column identifier = Column.of(group.getValue().stream().map(ReportedRule::id));
        return Stream.of(
            Stream.of(decoration.bold(group.getKey())),
            group.getValue().stream().map(rule -> new RuleEntry(rule, identifier).line(decoration)),
            Stream.of(NOTHING)
        ).flatMap(lines -> lines);
    }

    private Map<String, List<ReportedRule>> grouped() {
        return this.rules().stream().collect(
            Collectors.groupingBy(ReportedRule::group, LinkedHashMap::new, Collectors.toList())
        );
    }

    private Stream<String> summary(Decoration decoration) {
        String stated = "%s available · English: %s · Polish: %s".formatted(
            new Counted(this.rules().size(), RULE).written(),
            new Counted(this.available(Language.ENGLISH), RULE).written(),
            new Counted(this.available(Language.POLISH), RULE).written()
        );
        return Stream.of(
            decoration.succeeded() + decoration.green(stated),
            decoration.faint(INDENT + "Registry read in %s".formatted(this.elapsed().written()))
        );
    }

    private int available(Language language) {
        return (int) this.rules().stream().filter(rule -> rule.enabled().contains(language.label())).count();
    }
}
