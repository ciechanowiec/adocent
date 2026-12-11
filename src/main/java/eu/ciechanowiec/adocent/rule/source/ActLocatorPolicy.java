package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.JsonNode;

/**
 * The source kinds and archive formats whose catalog declares checked statutory locators.
 */
@UtilityClass
final class ActLocatorPolicy {

    private static final JsonNode CATALOG = new CarriedJson("source-formats").parsed();

    private static final List<String> TYPES = CATALOG.get("actLocators").get("sourceTypes")
        .valueStream().map(JsonNode::asString).toList();

    private static final List<String> SUFFIXES = CATALOG.get("formats").valueStream()
        .filter(format -> !format.get("actLocators").isEmpty())
        .flatMap(format -> format.get("suffixes").valueStream()).map(JsonNode::asString).toList();

    static boolean applies(BibliographyEntry entry) {
        return entry.type().filter(type -> TYPES.contains(type.id())).isPresent();
    }

    static boolean supported(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return SUFFIXES.stream().anyMatch(name::endsWith);
    }
}
