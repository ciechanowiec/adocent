package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.languagetool.polish.PolishNotation;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Whether punctuation paired across the sentences of one prose unit is complete.
 *
 * <p>LanguageTool ordinarily receives one sentence at a time, because a sentence is the narrowest
 * piece of prose adocent can place exactly in the sources. A parenthesis or quotation may contain
 * several sentences all the same. In that case each sentence shows LanguageTool only one side of a
 * pair that the paragraph as a whole completes, so the sentence-local finding is left out here.
 *
 * <p>The parenthesis closing a Polish point reference, as in {@code lit. f)}, has no mate and is
 * not counted, as the grammar check does not read it either.
 *
 * <p>Polish judges brackets and quotation marks with one rule, so its finding is left out only where
 * every kind of pair that rule reads is complete, the Polish low and high quotation marks included.
 *
 * @param brackets    whether round, square, and curly brackets are balanced and correctly nested
 * @param quotes      whether every straight double quotation mark has its mate
 * @param typographic whether every Polish low quotation mark is closed by a high one
 */
record PairedPunctuation(boolean brackets, boolean quotes, boolean typographic) {

    private static final String BRACKET_RULE = "EN_UNPAIRED_BRACKETS";

    private static final String QUOTE_RULE = "EN_UNPAIRED_QUOTES";

    private static final String POLISH_RULE = "PL_UNPAIRED_BRACKETS";

    private static final Pattern TYPOGRAPHIC_MARK = Pattern.compile("[^\\u201E\\u201D]");

    private static final Pattern TYPOGRAPHIC_PAIR = Pattern.compile("\\u201E\\u201D");

    private static final int PAIR = 2;

    /**
     * Reads the complete prose unit as a reader sees it.
     *
     * @param prose    the prose whose sentences belong together
     * @param readings the reader-visible form of each sentence
     * @param language the language of the document, which decides whether point references are read
     * @return the paired-punctuation state of the whole prose unit
     */
    static PairedPunctuation of(CheckedProse prose, SentenceReadings readings, Language language) {
        String shown = readings.namings(prose).stream()
            .map(naming -> PolishNotation.of(naming.shown(), language).paired())
            .collect(Collectors.joining(" "));
        return new PairedPunctuation(brackets(shown), quotes(shown), typographic(shown));
    }

    /**
     * Says whether one sentence-local finding remains meaningful at prose-unit scope.
     *
     * @param raised the finding LanguageTool raised from one sentence
     * @return whether the finding survives the complete punctuation reading
     */
    boolean keeps(LanguageToolFinding raised) {
        return switch (raised.rule().name()) {
            case BRACKET_RULE -> !this.brackets();
            case QUOTE_RULE -> !this.quotes();
            case POLISH_RULE -> !this.complete();
            default -> true;
        };
    }

    private boolean complete() {
        return this.brackets() && this.quotes() && this.typographic();
    }

    private static boolean brackets(String text) {
        String punctuation = text.replaceAll("[^()\\[\\]{}]", "");
        return reduced(punctuation).isEmpty();
    }

    private static String reduced(String punctuation) {
        String next = punctuation.replace("()", "").replace("[]", "").replace("{}", "");
        return next.equals(punctuation) ? next : reduced(next);
    }

    private static boolean typographic(String text) {
        return closed(TYPOGRAPHIC_MARK.matcher(text).replaceAll(""));
    }

    private static boolean closed(String marks) {
        String next = TYPOGRAPHIC_PAIR.matcher(marks).replaceAll("");
        return next.equals(marks) ? next.isEmpty() : closed(next);
    }

    private static boolean quotes(String text) {
        long counted = IntStream.range(0, text.length())
            .filter(at -> text.charAt(at) == '"')
            .filter(at -> at == 0 || text.charAt(at - 1) != '\\')
            .count();
        return counted % PAIR == 0;
    }
}
