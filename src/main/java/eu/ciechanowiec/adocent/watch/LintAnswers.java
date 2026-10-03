package eu.ciechanowiec.adocent.watch;

import eu.ciechanowiec.adocent.preview.WorkerAnswer.LintFailed;
import eu.ciechanowiec.adocent.preview.WorkerAnswer.Linted;
import java.util.function.Consumer;

/**
 * What receives the answers about a lint, one receiver for each kind of answer.
 *
 * @param linted   what receives the findings of a lint
 * @param unlinted what receives the reason a lint ended without a verdict
 */
record LintAnswers(Consumer<Linted> linted, Consumer<LintFailed> unlinted) {
}
