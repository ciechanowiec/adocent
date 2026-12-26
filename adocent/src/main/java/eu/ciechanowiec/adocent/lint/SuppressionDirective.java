package eu.ciechanowiec.adocent.lint;

import java.nio.file.Path;
import java.util.List;

/*
 * One suppression directive as it was read, before anything is known about the rules it names. The
 * rule IDs stay text here because whether a name is a rule at all is a question about the effective
 * registry rather than about the line, and the answer belongs to the validation that asks it.
 */
record SuppressionDirective(DirectiveKind kind, List<String> rules, Path path, int line) {

    SuppressionDirective {
        rules = List.copyOf(rules);
    }

    @Override
    public List<String> rules() {
        return List.copyOf(this.rules);
    }
}
