package eu.ciechanowiec.adocent.document.inline;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Supplied xref wording, distinguished from an automatic target label.
 *
 * <p>The native xref reader parses an attribute list only when an equals sign is present.
 * Only its first positional field supplies link text. Later fields and named options do not.
 * This reading keeps quoted empty text distinct from the absence of a positional field.
 *
 * @param written the raw bracket body, with original source geometry retained by its caller
 */
public record ReferenceText(String written) {

    private static final Pattern NAMED = Pattern.compile("^[\\p{L}\\p{N}_][\\p{L}\\p{M}\\p{N}_.-]*[ \\t]*=");

    private static final Pattern SPACE_REFERENCE = Pattern.compile("&#(?:[0-9]+|[xX][0-9a-fA-F]+);|&nbsp;");

    /**
     * Gives explicit wording, or absence when the renderer asks the target for its label.
     *
     * @return supplied text, preserving an explicitly empty quoted value
     */
    public Optional<String> supplied() {
        return this.value().map(ReferenceValue::text);
    }

    /**
     * Retains the source range so attribute options do not enter author-wording checks.
     *
     * @return the first supplied positional value and its original bracket-body offsets
     */
    public Optional<ReferenceValue> value() {
        if (this.written().isEmpty()) {
            return Optional.empty();
        }
        return this.written().contains("=") ? parsed(this.written().replace('\n', ' '))
            : Optional.of(new ReferenceValue(unescaped(this.written()), 0, this.written().length()));
    }

    /**
     * Detects supplied text that displays no non-whitespace character in the supported entity forms.
     *
     * @return whether explicit text is empty or consists of whitespace alone
     */
    public boolean blank() {
        return this.supplied().map(
            text -> SPACE_REFERENCE.matcher(text).replaceAll(
                match -> Matcher.quoteReplacement(new CharacterReferences(match.group()).resolved())
            )
        ).map(text -> text.codePoints().allMatch(ReferenceText::space)).orElse(false);
    }

    private static Optional<ReferenceValue> parsed(String text) {
        String leading = text.replaceFirst("^[ \\t]+", "");
        int offset = text.length() - leading.length();
        if (NAMED.matcher(leading).find()) {
            return Optional.empty();
        }
        return quoted(leading, offset).or(() -> positional(leading, offset));
    }

    private static Optional<ReferenceValue> quoted(String text, int offset) {
        boolean quoted = text.startsWith("\"") || text.startsWith("'");
        if (!quoted) {
            return Optional.empty();
        }
        char delimiter = text.charAt(0);
        return IntStream.range(1, text.length())
            .filter(position -> text.charAt(position) == delimiter && text.charAt(position - 1) != '\\')
            .findFirst().stream().mapToObj(
                end -> new ReferenceValue(
                    unescaped(text.substring(1, end).replace("\\" + delimiter, String.valueOf(delimiter))),
                    offset + 1, offset + end
                )
            ).findFirst();
    }

    private static Optional<ReferenceValue> positional(String text, int offset) {
        String first = text.split(",", -1)[0].replaceFirst("[ \\t]+$", "");
        return first.isEmpty() ? Optional.empty() : Optional.of(
            new ReferenceValue(unescaped(first), offset, offset + first.length())
        );
    }

    private static String unescaped(String text) {
        return text.replace("\\]", "]");
    }

    private static boolean space(int point) {
        return Character.isWhitespace(point) || Character.isSpaceChar(point);
    }
}
