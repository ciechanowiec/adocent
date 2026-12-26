package eu.ciechanowiec.adocent.rule.source.mail;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The header block of one message or part, read once into the first value of every header it writes.
 *
 * <p>A header that runs on over several lines is unfolded first, since a line opening with a space or
 * a tab continues the header above it. A header is named without regard to case, as mail names it,
 * and only the first header of a name counts, as the reader of a message sees it. A line that names no
 * header is passed over. The values are kept one byte to a character, as the block was written.
 *
 * @param values the value of the first header of each name, keyed by the name in lowercase
 */
record MailHead(Map<String, String> values) {

    private static final Pattern FOLDED = Pattern.compile("\\r?\\n[ \\t]+");

    private static final char COLON = ':';

    private static final String SPACE = " ";

    MailHead {
        values = Map.copyOf(values);
    }

    /**
     * Reads a header block.
     *
     * @param block the block, one byte to a character, without the blank line that closes it
     * @return the headers the block writes
     */
    static MailHead of(CharSequence block) {
        return new MailHead(
            FOLDED.matcher(block)
                .replaceAll(SPACE)
                .lines()
                .filter(line -> line.indexOf(COLON) > 0)
                .collect(
                    Collectors.toMap(
                        line -> line.substring(0, line.indexOf(COLON)).strip().toLowerCase(Locale.ROOT),
                        line -> line.substring(line.indexOf(COLON) + 1).strip(),
                        (first, _) -> first
                    )
                )
        );
    }

    /**
     * Gives one header of the block.
     *
     * @param name the name of the header, in any case
     * @return the value of the first header of that name, when the block writes one
     */
    Optional<String> value(String name) {
        return Optional.ofNullable(this.values().get(name.toLowerCase(Locale.ROOT)));
    }
}
