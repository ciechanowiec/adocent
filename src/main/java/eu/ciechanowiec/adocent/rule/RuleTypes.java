package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Language;
import eu.ciechanowiec.adocent.api.Rule;
import eu.ciechanowiec.adocent.api.RuleDescriptor;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.Severity;
import java.util.List;

/**
 * What a rule author writes and answers with: the rule itself, what it declares, and what it raises.
 */
record RuleTypes() {

    List<Class<?>> types() {
        return List.of(
            Rule.class,
            RuleDescriptor.class,
            RuleId.class,
            Language.class,
            Severity.class,
            Finding.class
        );
    }
}
