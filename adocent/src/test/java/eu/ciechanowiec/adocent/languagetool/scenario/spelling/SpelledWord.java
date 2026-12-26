package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import eu.ciechanowiec.adocent.facts.Finding;

/**
 * One spelling finding and the word of the line it is raised on.
 *
 * @param word    the source text the finding spans
 * @param finding the finding itself
 */
record SpelledWord(String word, Finding finding) {

    /**
     * Reads the word a finding spans on its line.
     *
     * @param line    the line the finding is raised on
     * @param finding the finding
     * @return the finding with the word it spans
     */
    static SpelledWord of(String line, Finding finding) {
        return new SpelledWord(line.substring(finding.span().startColumn() - 1, finding.span().endColumn()), finding);
    }
}
