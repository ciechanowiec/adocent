package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import eu.ciechanowiec.adocent.vocabulary.TermText.ItalicSpan;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Capitalized italic labels beside a control noun in the language being checked.
 *
 * @param written  the sentence reading with its italic delimiters retained
 * @param language the language whose control nouns establish a label
 */
record ControlLabels(String written, Language language) {

    private static final Pattern ENGLISH = Pattern.compile(
        "(?U)\\s+(?:buttons?|links?|(?:menu\\s+)?items?|tabs?|commands?|options?|controls?)\\b"
    );

    private static final Pattern PRECEDING = Pattern.compile("(?U)\\b(\\p{L}+)(?:\\s+menu)?\\s+$");

    private static final Set<String> POLISH = Set.of(
        "przycisk", "odnośnik", "link", "pozycja", "element", "opcja", "polecenie", "zakładka", "karta", "kontrolka"
    );

    /**
     * Reads complete labels without treating ordinary emphasis as a label declaration.
     *
     * @return the recognized labels at their positions within the supplied reading
     */
    List<ItalicSpan> all() {
        TermText text = new TermText(this.written());
        return text.italics().stream()
            .filter(span -> Character.isUpperCase(this.written().codePointAt(span.start())))
            .filter(span -> this.control(text.unmarked(), span)).toList();
    }

    private boolean control(String unmarked, ItalicSpan span) {
        return switch (this.language()) {
            case ENGLISH -> ENGLISH.matcher(unmarked.substring(span.end())).lookingAt();
            case POLISH -> PRECEDING.matcher(unmarked.substring(0, span.start())).results()
                .anyMatch(found -> polishControl(found.group(1)));
        };
    }

    private static boolean polishControl(String word) {
        return new WordReadings(Language.POLISH).of(word).stream()
            .anyMatch(
                reading -> WordReadings.tagged(reading, "subst:") && POLISH.contains(WordReadings.lemma(reading))
            );
    }
}
