package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.Sentence;
import eu.ciechanowiec.adocent.api.SourceSpan;
import eu.ciechanowiec.adocent.document.WordedSpan;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Reports a sentence that restates an earlier sentence.
 *
 * <p>A thought appears in exactly one place in a document, and a sentence that says an earlier
 * sentence again in other words leaves the reader unsure which wording is the one to trust. Two
 * sentences are read as saying the same thing when the directions the embedding model reads them
 * in lie within a fixed cosine of each other, and only a sentence of at least eight words of
 * author-written wording is read, because a short sentence points nowhere in particular. The text
 * of a table cell is not read, because the rows of a table state parallel facts in parallel words,
 * and a sentence is reported once,
 * at its own place, against the first earlier sentence it restates. The finding is a warning:
 * closeness points a reader at a probable restatement without proving one.
 */
record Restatement() implements BuiltInCheck {

    private static final int LEAST_WORDS = 8;

    private static final double RESTATED = 0.95;

    private static final Pattern BETWEEN_WORDS = Pattern.compile("[^\\p{L}\\p{N}]+");

    @Override
    public RuleId id() {
        return ProseReading.rule("Restatement");
    }

    @Override
    public List<Finding> findings(Document document) {
        List<EmbeddedSentence> earlier = new ArrayList<>();
        List<Finding> findings = new ArrayList<>();
        for (EmbeddedSentence sentence : embedded(document)) {
            restated(sentence, earlier).ifPresent(findings::add);
            earlier.add(sentence);
        }
        return List.copyOf(findings);
    }

    /*
     * The sentences are read through the model side by side, because the model reads one sentence
     * at a time on one thread and a document has as many sentences as it has, while the model reads
     * a sentence as the same direction whichever thread handed it over. The order the sentences are
     * written in is kept, so that a later sentence is still compared with the earlier ones.
     */
    private static List<EmbeddedSentence> embedded(Document document) {
        WordedSpan worded = WordedSpan.of(document);
        List<Lengthy> lengthy = new ProseReading(document).paragraphs().stream()
            .filter(paragraph -> paragraph.cell().isEmpty())
            .flatMap(paragraph -> paragraph.sentences().stream())
            .map(sentence -> new Lengthy(sentence, worded.wording(sentence.span())))
            .filter(sentence -> lengthy(sentence.wording()))
            .toList();
        return lengthy.parallelStream().map(Lengthy::embedded).toList();
    }

    private static boolean lengthy(String wording) {
        return BETWEEN_WORDS.splitAsStream(wording.strip()).filter(word -> !word.isEmpty()).count() >= LEAST_WORDS;
    }

    private static Optional<Finding> restated(EmbeddedSentence sentence, List<EmbeddedSentence> earlier) {
        return earlier.stream()
            .filter(candidate -> sentence.restates(candidate, RESTATED))
            .findFirst()
            .map(
                candidate -> Finding.at(
                    sentence.sentence(), said(sentence.sentence().span(), candidate.sentence().span())
                )
            );
    }

    private static String said(SourceSpan later, SourceSpan earlier) {
        return later.path().equals(earlier.path())
            ? "Sentence restates the sentence at line %d".formatted(earlier.startLine())
            : "Sentence restates the sentence at line %d of %s".formatted(earlier.startLine(), earlier.path());
    }

    /*
     * One sentence long enough to be read, with the wording the model reads it as.
     */
    private record Lengthy(Sentence sentence, String wording) {

        EmbeddedSentence embedded() {
            return new EmbeddedSentence(this.sentence(), EmbeddingModel.installed().embedding(this.wording()));
        }
    }
}
