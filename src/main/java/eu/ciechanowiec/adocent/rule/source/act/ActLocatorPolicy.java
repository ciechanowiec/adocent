package eu.ciechanowiec.adocent.rule.source.act;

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
public final class ActLocatorPolicy {

    private static final JsonNode CATALOG = new CarriedJson("source-formats").parsed();

    private static final List<String> TYPES = CATALOG.get("actLocators").get("sourceTypes")
        .valueStream().map(JsonNode::asString).toList();

    private static final List<String> SUFFIXES = CATALOG.get("formats").valueStream()
        .filter(format -> !format.get("actLocators").isEmpty())
        .flatMap(format -> format.get("suffixes").valueStream()).map(JsonNode::asString).toList();

    /**
     * Tells whether an entry names a source type whose locators name the units of an act.
     *
     * @param entry the bibliography entry
     * @return whether the act locators apply to the entry
     */
    public static boolean applies(BibliographyEntry entry) {
        return entry.type().filter(type -> TYPES.contains(type.id())).isPresent();
    }

    /**
     * Tells whether an archived file is in a format the act locators are read from.
     *
     * @param file the archived file
     * @return whether its suffix names such a format
     */
    public static boolean supported(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return SUFFIXES.stream().anyMatch(name::endsWith);
    }
}
