package eu.ciechanowiec.adocent.report;

import java.util.List;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;

/**
 * The languages and effective settings displayed beside one rule.
 *
 * @param enabled  the languages in which the rule runs
 * @param settings the printable settings for those languages
 */
public record ReportedSettings(List<String> enabled, String settings) {

    /** Keeps the language identities immutable. */
    public ReportedSettings {
        enabled = List.copyOf(enabled);
    }

    static ReportedSettings of(List<String> enabled, JsonNode entry) {
        JsonNode effective = JsonAnswer.required(entry, "effectiveSettings");
        String settings = enabled.stream().flatMap(
            language -> effective.get(language).propertyStream()
                .map(setting -> language + ":" + setting.getKey() + "=" + setting.getValue().toString())
        )
            .collect(Collectors.joining(" "));
        return new ReportedSettings(enabled, settings);
    }

    @Override
    public List<String> enabled() {
        return List.copyOf(this.enabled);
    }
}
