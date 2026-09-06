package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansions;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.rule.wording.Wording;
import eu.ciechanowiec.adocent.rule.wording.WordingCorpus;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Objects to an acronym used before the document expands it.
 *
 * <p>The rule reads the document as a whole rather than a line at a time, because an acronym is
 * either expanded earlier or it is not, and the same acronym may therefore be a defect on one line
 * and no defect at all three lines further down. The lines are walked in the order the document
 * writes them and every expansion is remembered as it is passed, so an acronym expanded on the line
 * that uses it is expanded before it is used.
 *
 * <p>An acronym the corpus names is treated as expanded from the first line, because such an acronym
 * is more familiar to a reader than the words it stands for. An acronym the project vocabulary names
 * is treated the same way: the corpus holds the acronyms every reader knows, while a subject brings
 * acronyms of its own that its readers know just as well, and the vocabulary is where a project
 * declares them.
 *
 * @param vocabulary the vocabulary the document declares its own terms in
 */
record Acronyms(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Pattern USED = Pattern.compile("\\b([A-Z]{3,5})\\b");

    private static final String FAMILIAR = "terminology/acronyms";

    @Override
    public RuleId id() {
        return TerminologyChecks.rule("Acronyms");
    }

    @Override
    public List<Finding> findings(Document document) {
        Collection<String> expanded = this.familiar();
        Collection<Finding> raised = new ArrayList<>();
        for (WordedLine line : new Wording(document).lines()) {
            expanded.addAll(expansions(line));
            raised.addAll(unexpanded(line, expanded));
        }
        return List.copyOf(raised);
    }

    /*
     * A multiword vocabulary entry can never equal an acronym, so what the vocabulary adds to the
     * corpus here is the single-word terms of the project.
     */
    private Collection<String> familiar() {
        Collection<String> known = new LinkedHashSet<>(new WordingCorpus(FAMILIAR).entries());
        known.addAll(this.vocabulary().accepted());
        return known;
    }

    private static List<String> expansions(WordedLine line) {
        return List.copyOf(AcronymExpansions.in(line.wording()));
    }

    private static List<Finding> unexpanded(WordedLine line, Collection<String> expanded) {
        return USED.matcher(line.wording())
            .results()
            .filter(match -> !expanded.contains(match.group(1)))
            .map(
                match -> line.found(
                    match, "'%s' is used before the document expands it".formatted(line.matched(match))
                )
            )
            .toList();
    }
}
