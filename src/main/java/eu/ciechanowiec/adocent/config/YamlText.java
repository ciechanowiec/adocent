package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.api.lowlevel.Parse;
import org.snakeyaml.engine.v2.events.CollectionStartEvent;
import org.snakeyaml.engine.v2.events.Event;
import org.snakeyaml.engine.v2.events.ScalarEvent;
import org.snakeyaml.engine.v2.exceptions.YamlEngineException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The text of a configuration file, read under the YAML 1.2 Core Schema.
 *
 * <p>Reading is deliberately narrow. The file has to hold exactly one document and may use neither an
 * alias nor a tag the Core Schema does not define, because either lets one place in the file change
 * the meaning of another. A duplicate key is refused for the same reason: it makes the file ambiguous
 * rather than merely redundant.
 *
 * <p>Under the Core Schema only {@code true} and {@code false} are booleans, so the {@code on} and
 * {@code off} that a rule entry is written with arrive as strings. That is what lets a rule entry and
 * a boolean be told apart at all.
 *
 * @param text the complete text of the configuration file
 */
public record YamlText(String text) {

    private static final String CORE_TAG_PREFIX = "tag:yaml.org,2002:";

    /**
     * Reads the text of a file that is known to exist.
     *
     * @param file the file to read
     * @return the text of the file
     */
    public static YamlText at(Path file) {
        try {
            return new YamlText(Files.readString(file));
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading %s failed".formatted(file), exception);
        }
    }

    /**
     * Reads the text into a tree the configuration schema can be checked against.
     *
     * @return the parsed configuration as a JSON tree
     * @throws FailedRunException when the text is not one YAML document under the Core Schema, or
     *                            uses an alias, a custom tag, or a duplicate key
     */
    public JsonNode parsed() {
        LoadSettings settings = LoadSettings.builder()
            .setAllowDuplicateKeys(false)
            .setAllowRecursiveKeys(false)
            .build();
        this.refuseAliasAndCustomTag(settings);
        return JsonMapper.builder().build().valueToTree(this.loaded(settings));
    }

    private Object loaded(LoadSettings settings) {
        List<Object> documents = new ArrayList<>();
        try {
            new Load(settings).loadAllFromString(this.text()).forEach(documents::add);
        } catch (YamlEngineException exception) {
            throw new FailedRunException(
                "The configuration file is not valid YAML: %s".formatted(exception.getMessage()),
                exception
            );
        }
        return single(documents);
    }

    private static Object single(List<Object> documents) {
        if (documents.size() != 1) {
            throw new FailedRunException(
                "The configuration file has to hold exactly one YAML document, but holds %d"
                    .formatted(documents.size())
            );
        }
        return documents.getFirst();
    }

    private void refuseAliasAndCustomTag(LoadSettings settings) {
        try {
            new Parse(settings).parseString(this.text()).forEach(YamlText::refuse);
        } catch (YamlEngineException exception) {
            throw new FailedRunException(
                "The configuration file is not valid YAML: %s".formatted(exception.getMessage()),
                exception
            );
        }
    }

    private static void refuse(Event event) {
        if (event.getEventId() == Event.ID.Alias) {
            throw new FailedRunException("The configuration file uses a YAML alias");
        }
        tagOf(event)
            .filter(tag -> !tag.startsWith(CORE_TAG_PREFIX))
            .ifPresent(YamlText::refuseTag);
    }

    /*
     * The event is read as one that may be absent, because a switch over a reference is complete
     * only with a null case, and a null case is reachable only from an absent event.
     */
    private static Optional<String> tagOf(@Nullable Event event) {
        return switch (event) {
            case ScalarEvent scalar -> scalar.getTag();
            case CollectionStartEvent collection -> collection.getTag();
            case null, default -> Optional.empty();
        };
    }

    private static void refuseTag(String tag) {
        throw new FailedRunException(
            "The configuration file uses the custom YAML tag %s".formatted(tag)
        );
    }
}
