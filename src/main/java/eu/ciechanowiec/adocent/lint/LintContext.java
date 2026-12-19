package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.document.engine.PrintedPages;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.readability.ProseMeasure;
import java.util.List;
import java.util.Set;

/**
 * What one lint run read and ran, beside what it found.
 *
 * <p>A report that says only what was wrong leaves a reader of an empty one wondering whether
 * anything was looked at. The context answers that: the language the document was read in, how many
 * rules ran over it, how much prose it holds, and about how many pages it takes once printed.
 *
 * @param document the path of the document, relative to the root of the project repository
 * @param language the language the document was read in
 * @param rules    how many distinct rules were selected across the document's checking languages
 * @param prose    how much prose the document holds
 * @param pages    about how many pages the document takes once printed, as A4 PDF output
 */
public record LintContext(
    String document, Language language, int rules, ProseMeasure prose, PrintedPages pages
) {

    /**
     * Measures the parsed document against the selection that actually ran.
     *
     * @param parsed      the checked document
     * @param identifiers the distinct rule identities actually selected
     * @param readings    the paragraph-language readings actually checked
     * @param repository  the repository the document and the pictures it shows belong to
     * @return the context reported beside its findings
     */
    public static LintContext of(
        ParsedDocument parsed, Set<RuleId> identifiers, List<ParsedDocument> readings, ProjectRepository repository
    ) {
        return new LintContext(
            parsed.document().input().toString(), parsed.document().language(), identifiers.size(),
            ProseMeasure.of(readings), PrintedPages.of(parsed.document(), repository)
        );
    }
}
