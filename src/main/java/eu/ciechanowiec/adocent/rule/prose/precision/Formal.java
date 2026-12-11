package eu.ciechanowiec.adocent.rule.prose.precision;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ProseMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.lexicon.LexicalCorpus;
import eu.ciechanowiec.adocent.lexicon.LexicalReplacement;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.corpus.ProseCorpus;
import eu.ciechanowiec.adocent.rule.prose.corpus.SwapSweep;
import eu.ciechanowiec.adocent.rule.prose.grammar.DirectWording;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Checks retained lexical mappings and complete constructions with plainer wording.
 *
 * <p>Transitive commence has a plain verb in the same inflection. The passive writing construction
 * gives herein an adverb role, but does not identify its referent or make its scope redundant.
 * Its advice asks the author to preserve that scope rather than proposing a fixed replacement.
 */
public record Formal() implements BuiltInCheck {

    private static final Bilingual<SwapSweep> SWEEP = Bilingual.of(
        language -> SwapSweep.of(
            ProseCorpus.of("formal", language),
            WordingCatalog.carried().text(ProseMessage.LEGALISM, language)
        )
    );

    private static final Map<String, String> START = new LexicalCorpus("english/commencement").replacements()
        .stream().collect(Collectors.toUnmodifiableMap(LexicalReplacement::pattern, LexicalReplacement::replacement));

    @Override
    public RuleId id() {
        return ProseReading.rule("Formal");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return Stream.concat(
            SWEEP.in(parsed).found(parsed).stream(),
            english(parsed).flatMap(Formal::in)
        ).toList();
    }

    /*
     * The transitive and passive constructions are English grammar, so a Polish document is read with
     * the corpus alone.
     */
    private static Stream<AuthoredSentence> english(ParsedDocument parsed) {
        return parsed.document().language() == Language.ENGLISH
            ? AuthoredSentence.of(parsed).stream()
            : Stream.empty();
    }

    private static Stream<Finding> in(AuthoredSentence sentence) {
        DirectWording wording = new DirectWording(sentence.text());
        return Stream.concat(
            wording.commencement().stream().map(
                match -> sentence.found(
                    match.start(), match.end(),
                    "'%s' means '%s' in this complete transitive construction".formatted(
                        match.group(), START.get(match.group().toLowerCase(Locale.ROOT))
                    )
                )
            ),
            wording.herein().stream().map(
                match -> sentence.found(
                    match.start("word"), match.end("word"),
                    "Use plainer wording for 'herein' while preserving the intended scope"
                )
            )
        );
    }
}
