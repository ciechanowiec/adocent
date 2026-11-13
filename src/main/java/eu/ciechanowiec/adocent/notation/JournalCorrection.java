package eu.ciechanowiec.adocent.notation;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A journal repair preserves each captured component and converts only an unambiguous numeric date.
 *
 * <p>A journal family with a closed list of issuers replaces a recognizable spelling of one issuer with
 * that issuer's single accepted abbreviation. A spelling that fits several issuers, or none, stays as
 * written, so the repair fails validation and the author receives the accepted forms instead.
 *
 * @param match   the named components supplied by the shared recognition grammar
 * @param issuers the closed issuer list of the journal family, empty when its issuers are open
 */
record JournalCorrection(MatchResult match, List<JournalIssuer> issuers) {

    private static final String ISSUER = "issuer";

    private static final String SERIES = "series";

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([a-z]+)}");

    private static final DateTimeFormatter NUMERIC_DATE = DateTimeFormatter.ofPattern("d.M.uuuu")
        .withResolverStyle(ResolverStyle.STRICT);

    private static final DateTimeFormatter NAMED_DATE = DateTimeFormatter.ofPattern(
        "d MMMM uuuu", Locale.forLanguageTag("pl")
    );

    /**
     * Keeps the issuer list immutable.
     */
    JournalCorrection {
        issuers = List.copyOf(issuers);
    }

    Optional<String> apply(String template) {
        boolean omitted = this.match().namedGroups().keySet().stream()
            .anyMatch(name -> this.match().start(name) >= 0 && !template.contains("${" + name + "}"));
        if (omitted) {
            return Optional.empty();
        }
        return Optional.of(
            PLACEHOLDER.matcher(template).replaceAll(
                placeholder -> Matcher.quoteReplacement(
                    this.normalized(
                        placeholder.group(1), Optional.ofNullable(this.match().group(placeholder.group(1))).orElse("")
                    )
                )
            )
        );
    }

    private String normalized(String name, String value) {
        String normalized = value.replaceAll("(?U)\\s+", " ");
        if (SERIES.equals(name)) {
            return normalized.toUpperCase(Locale.ROOT);
        }
        return "date".equals(name) ? date(normalized) : this.issuer(name, normalized);
    }

    private String issuer(String name, String written) {
        List<JournalIssuer> named = this.issuers().stream().filter(issuer -> issuer.named(written)).toList();
        return ISSUER.equals(name) && named.size() == 1 ? named.getFirst().form() : written;
    }

    private static String date(String normalized) {
        try {
            return LocalDate.parse(normalized, NUMERIC_DATE).format(NAMED_DATE);
        } catch (DateTimeException _) {
            return normalized;
        }
    }
}
