package eu.ciechanowiec.adocent.wording;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The arguments one wording fills, read as the formatter reads its specifiers.
 *
 * <p>A specifier without an explicit index takes the next ordinary argument, so {@code %s ... %s}
 * and {@code %2$s ... %1$s} fill the same two arguments in a different order. A translation may
 * therefore reorder what it quotes, and still has to fill every argument the other language fills
 * with the same conversion. The literal percent sign and the line separator fill no argument.
 *
 * @param text the wording in one language
 */
record Placeholders(String text) {

    private static final String INDEX = "index";

    private static final String CONVERSION = "conversion";

    private static final Pattern SPECIFIER = Pattern.compile(
        "%(?:(?<index>[1-9][0-9]*)\\$)?[-#+ 0,(]*[0-9]*(?:\\.[0-9]+)?(?<conversion>[a-zA-Z%])"
    );

    private static final Set<String> UNFILLED = Set.of("%", "n");

    /**
     * Gives each filled argument with its conversion, as {@code 1s} for a first argument read as text.
     *
     * @return the filled arguments, without their order or repetition
     */
    Set<String> filled() {
        List<MatchResult> arguments = SPECIFIER.matcher(this.text()).results()
            .filter(specifier -> !UNFILLED.contains(specifier.group(CONVERSION))).toList();
        List<MatchResult> ordinary = arguments.stream()
            .filter(specifier -> Optional.ofNullable(specifier.group(INDEX)).isEmpty()).toList();
        return arguments.stream().map(
            specifier -> Optional.ofNullable(specifier.group(INDEX))
                .orElseGet(() -> String.valueOf(ordinary.indexOf(specifier) + 1)) + specifier.group(CONVERSION)
        ).collect(Collectors.toUnmodifiableSet());
    }
}
