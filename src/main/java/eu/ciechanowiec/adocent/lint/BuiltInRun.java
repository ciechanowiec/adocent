package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.convention.ConventionChecks;
import eu.ciechanowiec.adocent.rule.diagram.DiagramChecks;
import eu.ciechanowiec.adocent.rule.markup.MarkupChecks;
import eu.ciechanowiec.adocent.rule.prose.ProseChecks;
import eu.ciechanowiec.adocent.rule.readability.ReadabilityChecks;
import eu.ciechanowiec.adocent.rule.structure.StructureChecks;
import eu.ciechanowiec.adocent.rule.terminology.TerminologyChecks;
import java.util.List;
import java.util.stream.Stream;

/**
 * The built-in rules run against one document, and what they raised.
 *
 * <p>A built-in rule is a class of the JAR while its identity, its languages and its severity are
 * entries of the catalog resource. Joining the two happens here: a check whose rule ID the catalog
 * does not carry runs against nothing, which is what stops a class that was never registered from
 * reaching a document, and the severity a finding carries is the severity the catalog declares
 * rather than one the class chose.
 *
 * @param document      the parsed document to check
 * @param configuration the configuration values that apply to it
 */
record BuiltInRun(Document document, EffectiveConfiguration configuration) {

    /**
     * Runs every built-in rule the gate lets through.
     *
     * @return the findings the built-in rules raised, in the order the rules raised them
     */
    List<RaisedFinding> raised() {
        return this.checks().flatMap(check -> this.raised(check).stream()).toList();
    }

    private List<RaisedFinding> raised(BuiltInCheck check) {
        return this.configuration().catalog().rule(check.id())
            .filter(declared -> declared.appliesTo(this.document().language()))
            .filter(declared -> this.configuration().enabled(declared.id()))
            .map(declared -> this.raised(declared, check))
            .orElseGet(List::of);
    }

    private List<RaisedFinding> raised(BuiltInRule declared, BuiltInCheck check) {
        return check.findings(this.document()).stream()
            .map(finding -> named(declared, finding))
            .toList();
    }

    private Stream<BuiltInCheck> checks() {
        return Stream.of(
            new StructureChecks(this.configuration()).all(),
            new MarkupChecks().all(),
            new ProseChecks().all(),
            new TerminologyChecks().all(),
            new ConventionChecks().all(),
            new ReadabilityChecks(this.configuration()).all(),
            new DiagramChecks().all()
        ).flatMap(List::stream);
    }

    /*
     * The rule ID comes from the catalog entry the check was matched to rather than from the check,
     * which is what keeps a finding named by the registry that the configuration addresses.
     */
    private static RaisedFinding named(BuiltInRule declared, Finding raised) {
        return new RaisedFinding(declared.id(), raised, declared.severity());
    }
}
