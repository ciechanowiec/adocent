package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;

/**
 * Some built-in rules run against one document, and what they raised.
 *
 * <p>A built-in rule is a class of the JAR while its identity, its languages and its severity are
 * entries of the catalog resource. Joining the two happens here: a check whose rule ID the catalog
 * does not carry runs against nothing, which is what stops a class that was never registered from
 * reaching a document, and the severity a finding carries is the severity the catalog declares
 * rather than one the class chose.
 *
 * <p>The checks read the document side by side, because each reads a document that nothing changes
 * and raises findings of its own, and a document has more checks than a thread reads in the time
 * the slowest of them takes. What the checks raised is handed back in the order the checks are
 * asked in, so what a run reports is the same however many threads read.
 *
 * @param parsed        the parsed document to check, with its native facts
 * @param configuration the configuration values that apply to it
 * @param checks        the checks to run, in the order they are asked
 */
record BuiltInRun(ParsedDocument parsed, EffectiveConfiguration configuration, List<BuiltInCheck> checks) {

    BuiltInRun {
        checks = List.copyOf(checks);
    }

    /**
     * Runs every check the gate lets through.
     *
     * @return the findings the built-in rules raised, in the order the rules raised them
     */
    List<RaisedFinding> raised() {
        return this.checks().parallelStream().flatMap(check -> this.raised(check).stream()).toList();
    }

    private List<RaisedFinding> raised(BuiltInCheck check) {
        return this.declared(check)
            .map(declared -> this.raised(declared, check))
            .orElseGet(List::of);
    }

    private List<RaisedFinding> raised(BuiltInRule declared, BuiltInCheck check) {
        return check.findings(this.parsed()).stream()
            .map(finding -> named(declared, finding))
            .toList();
    }

    /**
     * Says whether the gate lets a check through.
     *
     * @param check the check to ask about
     * @return whether the check runs against the document
     */
    boolean runs(BuiltInCheck check) {
        return this.declared(check).isPresent();
    }

    private Optional<BuiltInRule> declared(BuiltInCheck check) {
        return this.configuration().catalog().rule(check.id())
            .filter(declared -> declared.appliesTo(this.parsed().document().language()))
            .filter(declared -> this.configuration().enabled(declared.id()));
    }

    /*
     * The rule ID comes from the catalog entry the check was matched to rather than from the check,
     * which is what keeps a finding named by the registry that the configuration addresses.
     */
    private static RaisedFinding named(BuiltInRule declared, Finding raised) {
        return new RaisedFinding(declared.id(), raised, declared.severity());
    }
}
