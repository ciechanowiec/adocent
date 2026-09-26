package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.document.WordedSpan;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.ConfiguredSetting;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a document whose readability index stands above the configured cap.
 *
 * <p>The index adds the average number of words a sentence runs to the percentage of words running
 * longer than six letters, which is the reading the specification fixes. A sentence that runs on
 * and a word that runs on are the two things a reader carries at once, so a document may trade one
 * against the other and still read easily, and the cap is the cap of the sum rather than of either.
 *
 * <p>The measurement is of the document, so the finding is raised against the document. The cap
 * differs by language because the same figure means different reading in the two: Polish writes
 * longer words for the same wording, and the built-in cap for Polish allows for that.
 *
 * @param configuration the effective configuration of the run, which carries the cap
 */
record Index(EffectiveConfiguration configuration) implements BuiltInCheck {

    private static final int LONG_WORD = 6;

    private static final int PERCENT = 100;

    @Override
    public RuleId id() {
        return ReadabilityChecks.rule("Index");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        int cap = new ConfiguredSetting(this.configuration(), this.id()).value();
        List<Sentence> sentences = document.sentences();
        List<String> words = words(sentences, WordedSpan.of(parsed));
        return Optional.of(words)
            .filter(read -> !read.isEmpty() && !sentences.isEmpty())
            .map(read -> new RoundedMean(index(read, sentences.size())))
            .filter(index -> index.above(cap))
            .map(index -> said(document, index, cap))
            .stream()
            .toList();
    }

    private static List<String> words(Collection<Sentence> sentences, WordedSpan wording) {
        return sentences.stream()
            .map(sentence -> new ProseWords(wording.wording(sentence.span())))
            .map(ProseWords::all)
            .flatMap(List::stream)
            .toList();
    }

    private static double index(List<String> words, int sentences) {
        long lengthy = words.stream()
            .filter(word -> word.codePointCount(0, word.length()) > LONG_WORD)
            .count();
        return (double) words.size() / sentences + (double) lengthy * PERCENT / words.size();
    }

    private static Finding said(DocumentElement document, RoundedMean index, int cap) {
        return Finding.at(
            document,
            ("The readability index of the document is %s, exceeding the cap of %d; shorten the "
                + "sentences or choose shorter words").formatted(index.written(), cap)
        );
    }
}
