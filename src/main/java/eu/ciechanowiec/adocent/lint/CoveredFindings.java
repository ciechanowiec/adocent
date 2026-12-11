package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

/**
 * The findings that repeat a problem another finding on the same words already reports.
 *
 * <p>Some problems draw a finding from more than one rule, and the repairs the findings ask for may
 * contradict each other. A time written as {@code 9am} breaks the twenty-four hour convention, and
 * the rules about the case and the spacing of a meridiem marker ask for {@code 9 a.m.} and
 * {@code 9 am}, which break that convention still. The finding of a covered rule is therefore dropped
 * when the rule covering it reports words starting at the same place. A time word such as
 * {@code w chwili obecnej} is reported as relative time, and the shorter word the wordy-phrase rule
 * would ask for is itself a relative time, so the time rule covers the wordy-phrase rule.
 *
 * <p>The LanguageTool policy names the LanguageTool rules a built-in rule covers in the same way,
 * such as the spelling rule that reports a British spelling the American-spelling rule reports.
 * A covered finding stays when its covering rule is off or reports nothing there, so each problem is
 * still reported once.
 */
@UtilityClass
final class CoveredFindings {

    private static final String LANGUAGE_TOOL = "LanguageTool";

    private static final Map<RuleId, Set<RuleId>> COVERED = Stream.concat(
        Stream.of(
            Map.entry(
                RuleId.of("Convention", "Clock"), Set.of(
                    RuleId.of("Convention", "DateCase"), RuleId.of("Convention", "DateSpacing")
                )
            ),
            Map.entry(RuleId.of("Prose", "RelativeTime"), Set.of(RuleId.of("Prose", "TooWordy")))
        ),
        new CarriedJson("languagetool-policy").parsed().get("coveredByBuiltIn").valueStream().map(
            entry -> Map.entry(
                RuleId.written(entry.get("rule").asString()).orElseThrow(),
                entry.get("ids").valueStream().map(id -> RuleId.of(LANGUAGE_TOOL, id.asString()))
                    .collect(Collectors.toUnmodifiableSet())
            )
        )
    ).collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));

    /**
     * Drops every finding that a finding of a rule covering it repeats.
     *
     * @param found every finding the run raised
     * @return the findings no other finding repeats, in the order given
     */
    static List<RaisedFinding> kept(Collection<RaisedFinding> found) {
        Set<Place> covering = found.stream().flatMap(CoveredFindings::covering).collect(
            Collectors.toUnmodifiableSet()
        );
        return found.stream().filter(raised -> !covering.contains(Place.of(raised.rule(), raised.span()))).toList();
    }

    private static Stream<Place> covering(RaisedFinding raised) {
        return COVERED.getOrDefault(raised.rule(), Set.of()).stream().map(rule -> Place.of(rule, raised.span()));
    }

    /**
     * Gives the rules each covering rule covers.
     *
     * @return every covering rule with the rules whose findings on the same words it drops
     */
    static Map<RuleId, Set<RuleId>> covered() {
        return COVERED;
    }

    /*
     * Where a rule's finding starts, which is the same place for two findings on the same words.
     */
    private record Place(RuleId rule, Path path, int line, int column) {

        private static Place of(RuleId rule, SourceSpan span) {
            return new Place(rule, span.path(), span.startLine(), span.startColumn());
        }
    }
}
