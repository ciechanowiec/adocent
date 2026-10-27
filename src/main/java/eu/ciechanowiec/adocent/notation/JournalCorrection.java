package eu.ciechanowiec.adocent.notation;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A journal repair preserves each captured component and converts only an unambiguous numeric date.
 *
 * @param match the named components supplied by the shared recognition grammar
 */
record JournalCorrection(MatchResult match) {

    private static final String SERIES = "series";

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([a-z]+)}");

    private static final DateTimeFormatter NUMERIC_DATE = DateTimeFormatter.ofPattern("d.M.uuuu")
        .withResolverStyle(ResolverStyle.STRICT);

    private static final DateTimeFormatter NAMED_DATE = DateTimeFormatter.ofPattern(
        "d MMMM uuuu", Locale.forLanguageTag("pl")
    );

    Optional<String> apply(String template) {
        boolean omitted = this.match().namedGroups().keySet().stream()
            .anyMatch(name -> this.match().start(name) >= 0 && !template.contains("${" + name + "}"));
        if (omitted) {
            return Optional.empty();
        }
        return Optional.of(
            PLACEHOLDER.matcher(template).replaceAll(
                placeholder -> Matcher.quoteReplacement(
                    normalized(
                        placeholder.group(1), Optional.ofNullable(this.match().group(placeholder.group(1))).orElse("")
                    )
                )
            )
        );
    }

    private static String normalized(String name, String value) {
        String normalized = value.replaceAll("(?U)\\s+", " ");
        if (SERIES.equals(name)) {
            return normalized.toUpperCase(Locale.ROOT);
        }
        return "date".equals(name) ? date(normalized) : normalized;
    }

    private static String date(String normalized) {
        try {
            return LocalDate.parse(normalized, NUMERIC_DATE).format(NAMED_DATE);
        } catch (DateTimeException _) {
            return normalized;
        }
    }
}
