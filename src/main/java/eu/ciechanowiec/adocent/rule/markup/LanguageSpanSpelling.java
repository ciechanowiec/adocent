package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.document.AuthorWording;
import eu.ciechanowiec.adocent.document.LanguageMarks;
import eu.ciechanowiec.adocent.document.ParagraphLanguages;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.languagetool.LanguageToolEngines;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.languagetool.JLanguageTool;
import org.languagetool.rules.spelling.SpellingCheckRule;

/**
 * Rejects a misspelled word in a language span outside full paragraph-language checking.
 *
 * <p>The spelling rule of the document language leaves marked wording alone, so a Polish example in
 * an English document is not reported as a misspelled English word. The dictionary of the marked
 * language reads it instead, which keeps a typing slip inside the example reported. Whole marked
 * paragraphs use their language's original rule identities instead. Wording marked with a language
 * adocent has no dictionary for is read by neither.
 *
 * @param vocabulary the words the project accepts in any language
 */
record LanguageSpanSpelling(Vocabulary vocabulary) implements BuiltInCheck {

    private static final Pattern WORD = Pattern.compile("\\p{L}[\\p{L}'\\x{2019}-]*\\p{L}|\\p{L}");

    @Override
    public RuleId id() {
        return MarkupReading.rule("LanguageSpanSpelling");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        AuthorWording wording = new AuthorWording(parsed);
        LanguageMarks marks = new LanguageMarks(parsed.document().source());
        Set<Integer> routed = new ParagraphLanguages(parsed).routedLines();
        return Stream.of(Language.values())
            .flatMap(language -> this.checked(marks, wording, language, routed).stream())
            .toList();
    }

    private List<Finding> checked(
        LanguageMarks marks, AuthorWording wording, Language language, Set<Integer> routed
    ) {
        List<WordedLine> lines = marks.in(language.label(), wording::inline, routed).stream()
            .map(WordedLine::new)
            .filter(line -> !line.wording().isBlank())
            .toList();
        if (lines.isEmpty()) {
            return List.of();
        }
        return new LanguageToolEngines().with(language, engine -> this.misspelled(lines, speller(engine), language));
    }

    private List<Finding> misspelled(List<WordedLine> lines, SpellingCheckRule speller, Language language) {
        return lines.stream()
            .flatMap(
                line -> WORD.matcher(line.wording()).results()
                    .filter(word -> !this.vocabulary().accepts(word.group()) && wrong(speller, word.group()))
                    .map(word -> line.found(word, said(word.group(), language)))
            )
            .toList();
    }

    private static SpellingCheckRule speller(JLanguageTool engine) {
        return engine.getAllRules().stream()
            .filter(SpellingCheckRule.class::isInstance)
            .map(SpellingCheckRule.class::cast)
            .findFirst()
            .orElseThrow(() -> new FailedRunException("LanguageTool carries no spelling rule for the marked language"));
    }

    private static boolean wrong(SpellingCheckRule speller, String word) {
        try {
            return speller.isMisspelled(word);
        } catch (IOException exception) {
            throw new FailedRunException("LanguageTool cannot check the spelling of " + word, exception);
        }
    }

    private static String said(String word, Language language) {
        return "'%s' is misspelled in wording marked as %s".formatted(
            word, language == Language.POLISH ? "Polish" : "English"
        );
    }
}
