package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * The written forms that term-form findings report, read from their messages in either language.
 *
 * <p>The written form opens the English message and follows "zamiast" in the Polish one.
 */
@UtilityClass
final class ReportedForms {

    private static final Pattern WRITTEN = Pattern.compile(
        "^'(?<english>.*)' conflicts with the document's form|^Napisz '.*' zamiast '(?<polish>.*)', tak jak"
    );

    static List<String> of(List<Finding> findings) {
        return findings.stream()
            .map(Finding::message)
            .map(message -> WRITTEN.matcher(message).results().findFirst().orElseThrow())
            .map(match -> Optional.ofNullable(match.group("english")).orElseGet(() -> match.group("polish")))
            .toList();
    }
}
