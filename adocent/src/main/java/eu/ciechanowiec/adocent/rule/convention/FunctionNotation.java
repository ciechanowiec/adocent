package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.wording.AuthoredSentence;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * One explicitly declared function application, tied to its actual expanded occurrence.
 *
 * <p>The return construction establishes notation, not mathematical correctness. Its operand need
 * not equal the argument. Physical spans alone lose ownership when a file is included twice.
 *
 * @param position the expanded source line containing the application
 * @param span     its physical source location
 */
record FunctionNotation(int position, SourceSpan span) {

    private static final Pattern DECLARATION = Pattern.compile(
        "\\s*The\\s+function\\s+(?<application>[a-z]\\([a-z]\\))\\s+returns\\s+"
            + "(?:the\\s+square\\s+of\\s+)?[a-z](?:\\s+for\\s+(?:the|a|an|this|that|these|those|"
            + "my|your|our|their|his|her)"
            + "\\s+\\p{L}+(?:\\(s\\))?)?[.!]\\s*",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS
    );

    /**
     * Reads exact notation spans from intact complete native declarations.
     *
     * @param parsed the document to read
     * @return applications with their separate native occurrences
     */
    static Set<FunctionNotation> of(ParsedDocument parsed) {
        return AuthoredSentence.of(parsed).stream().flatMap(
            sentence -> {
                Matcher declaration = DECLARATION.matcher(sentence.text());
                return declaration.matches() ? Stream.of(at(sentence, declaration.toMatchResult()))
                    : Stream.empty();
            }
        ).collect(Collectors.toUnmodifiableSet());
    }

    private static FunctionNotation at(AuthoredSentence sentence, MatchResult declaration) {
        int start = sentence.offset() + declaration.start("application");
        int end = sentence.offset() + declaration.end("application");
        String before = sentence.source().raw().substring(0, start);
        int preceding = Math.toIntExact(before.chars().filter(letter -> letter == '\n').count());
        return new FunctionNotation(
            sentence.source().firstLine() + preceding,
            sentence.source().spanOf(start, end)
        );
    }
}
