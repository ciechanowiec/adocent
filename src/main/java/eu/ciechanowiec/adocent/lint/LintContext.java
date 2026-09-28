package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.document.PrintedPages;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.readability.ProseMeasure;

/**
 * What one lint run read and ran, beside what it found.
 *
 * <p>A report that says only what was wrong leaves a reader of an empty one wondering whether
 * anything was looked at. The context answers that: the language the document was read in, how many
 * rules ran over it, how much prose it holds, and about how many pages it takes once printed.
 *
 * @param document the path of the document, relative to the root of the project repository
 * @param language the language the document was read in
 * @param rules    how many distinct rules were selected for the document language
 * @param prose    how much prose the document holds
 * @param pages    about how many pages the document takes once printed, as A4 PDF output
 */
public record LintContext(
    String document, Language language, int rules, ProseMeasure prose, PrintedPages pages
) {
}
