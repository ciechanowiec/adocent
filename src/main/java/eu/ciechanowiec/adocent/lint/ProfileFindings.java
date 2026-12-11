package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.config.ConfiguredConversion;
import eu.ciechanowiec.adocent.config.ConversionProfile;
import eu.ciechanowiec.adocent.config.RuleSelection;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.registry.BuiltInRule;
import eu.ciechanowiec.adocent.rule.ProjectRuleSet;
import eu.ciechanowiec.adocent.rule.markup.anchor.ProfileXrefTargets;
import java.util.List;

/**
 * The findings each conversion profile of the configuration file raises over one document.
 *
 * <p>A profile is read for the cross-references its conditionals break, and for nothing else. The
 * findings are raised under the rule rejecting a cross-reference to an undeclared anchor, with the
 * severity of that rule, and a selection without that rule reads no profile.
 *
 * @param rules     the rules and configuration of the project repository
 * @param parsed    the document as written
 * @param selection the rules the run selected
 */
record ProfileFindings(ProjectRuleSet rules, ParsedDocument parsed, RuleSelection selection) {

    /**
     * Reads every profile over the document.
     *
     * @return the findings of every profile, under the rule they are raised for
     */
    List<RaisedFinding> raised() {
        RuleId rule = ProfileXrefTargets.id();
        return this.selection().configuration().catalog().rule(rule)
            .filter(declared -> this.selection().contains(declared.id()))
            .map(this::raised)
            .orElseGet(List::of);
    }

    private List<RaisedFinding> raised(BuiltInRule declared) {
        return new ConfiguredConversion(this.rules().configuration()).profiles().stream()
            .flatMap(profile -> this.found(profile).stream())
            .map(finding -> new RaisedFinding(declared.id(), finding, declared.severity()))
            .toList();
    }

    private List<Finding> found(ConversionProfile profile) {
        return new ProfileXrefTargets(profile.name(), profile.attributes()).findings(this.parsed());
    }
}
