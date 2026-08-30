package eu.ciechanowiec.adocent.languagetool;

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
 * @param brackets whether round, square, and curly brackets are balanced and correctly nested
 * @param quotes   whether every straight double quotation mark has its mate
 */
record PairedPunctuation(boolean brackets, boolean quotes) {

    private static final String BRACKET_RULE = "EN_UNPAIRED_BRACKETS";

    private static final String QUOTE_RULE = "EN_UNPAIRED_QUOTES";

    private static final int PAIR = 2;

    /**
     * Reads the complete prose unit as a reader sees it.
     *
     * @param prose    the prose whose sentences belong together
     * @param readings the reader-visible form of each sentence
     * @return the paired-punctuation state of the whole prose unit
     */
    static PairedPunctuation of(CheckedProse prose, SentenceReadings readings) {
        String shown = prose.sentences().stream()
            .map(sentence -> readings.naming(sentence).shown())
            .collect(Collectors.joining(" "));
        return new PairedPunctuation(brackets(shown), quotes(shown));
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
            default -> true;
        };
    }

    private static boolean brackets(String text) {
        String punctuation = text.replaceAll("[^()\\[\\]{}]", "");
        return reduced(punctuation).isEmpty();
    }

    private static String reduced(String punctuation) {
        String next = punctuation.replace("()", "").replace("[]", "").replace("{}", "");
        return next.equals(punctuation) ? next : reduced(next);
    }

    private static boolean quotes(String text) {
        long counted = IntStream.range(0, text.length())
            .filter(at -> text.charAt(at) == '"')
            .filter(at -> at == 0 || text.charAt(at - 1) != '\\')
            .count();
        return counted % PAIR == 0;
    }
}
