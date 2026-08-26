package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.SequencedCollection;

/**
 * Rejects a paragraph written with one sentence on each source line.
 *
 * <p>Writing a sentence per line makes a version-control diff show one changed sentence instead of
 * one changed paragraph, which is exactly why it is tempting. It also makes the source stop looking
 * like the prose it is: the author edits lines rather than paragraphs, and the rhythm of the writing
 * goes with it. This document set writes paragraphs as continuous prose and reads diffs by word.
 */
record OneSentencePerLine() implements BuiltInCheck {

    private static final String OPENERS = ".=*#-|/+:[";

    private static final String CLOSERS = ".?!";

    private static final List<String> SKIPPED = List.of("image:", "//");

    private static final int RUN = 2;

    private static final int FIRST = 1;

    @Override
    public RuleId id() {
        return MarkupReading.rule("OneSentencePerLine");
    }

    @Override
    public List<Finding> findings(Document document) {
        Collection<Finding> raised = new ArrayList<>();
        List<MarkupLine> run = new ArrayList<>();
        for (MarkupLine line : new MarkupReading(document).lines()) {
            if (sentence(line)) {
                run.add(line);
            } else {
                closed(raised, run);
                run.clear();
            }
        }
        closed(raised, run);
        return List.copyOf(raised);
    }

    private static void closed(Collection<Finding> raised, SequencedCollection<MarkupLine> run) {
        if (run.size() >= RUN) {
            raised.add(
                new Finding(
                    run.getFirst().at(FIRST),
                    "Consecutive lines each end a sentence, where a paragraph is written as continuous "
                        + "prose",
                    Optional.empty()
                )
            );
        }
    }

    private static boolean sentence(MarkupLine line) {
        String stripped = line.token();
        return line.prose() && !line.inTable() && written(stripped);
    }

    /*
     * An empty line ends no sentence, and neither does a line whose last character is not one a
     * sentence is closed with.
     */
    private static boolean written(String stripped) {
        return !stripped.isEmpty() && ended(stripped);
    }

    /*
     * A line that opens with a list marker or a delimiter is notation rather than a sentence, and so
     * is a line that opens with anything the rule is told to pass over.
     */
    private static boolean ended(String stripped) {
        return OPENERS.indexOf(stripped.charAt(0)) < 0
            && SKIPPED.stream().noneMatch(stripped::startsWith)
            && CLOSERS.indexOf(stripped.charAt(stripped.length() - 1)) >= 0;
    }
}
