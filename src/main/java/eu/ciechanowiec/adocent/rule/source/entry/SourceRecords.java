package eu.ciechanowiec.adocent.rule.source.entry;

import eu.ciechanowiec.adocent.facts.SourceClass;
import eu.ciechanowiec.adocent.facts.message.FindingWording;
import eu.ciechanowiec.adocent.facts.message.SourceCatalogMessage;
import eu.ciechanowiec.adocent.facts.message.SourceLegalShapeMessage;
import eu.ciechanowiec.adocent.facts.term.SourceType;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.JsonNode;

/**
 * Source-record field declarations shared with the manual.
 */
@UtilityClass
public final class SourceRecords {

    private static final JsonNode CATALOG = new CarriedJson("source-records").parsed();

    static FindingWording expected(String shape) {
        return wording(CATALOG.get("shapes").get(shape).get("expected").asString());
    }

    /**
     * Reads every source type the source-record catalog declares.
     *
     * @return the source types, in catalog order
     */
    public static List<SourceTypes> types() {
        return CATALOG.get("types").valueStream().map(SourceRecords::type).toList();
    }

    static List<SourceClasses> classes() {
        return CATALOG.get("classes").valueStream().map(SourceRecords::sourceClass).toList();
    }

    private static SourceTypes type(JsonNode entry) {
        String identifier = entry.get("id").asString();
        SourceType identity = Arrays.stream(SourceType.values()).filter(type -> type.id().equals(identifier))
            .findFirst().orElseThrow(() -> new FailedRunException("Unknown source type identity: " + identifier));
        return new SourceTypes(
            identity, fields(entry.get("required")), fields(entry.get("optional")),
            entry.get("statusRequired").asBoolean()
        );
    }

    private static SourceClasses sourceClass(JsonNode entry) {
        return new SourceClasses(
            SourceClass.valueOf(enumName(entry.get("id").asString())),
            (SourceCatalogMessage) wording(entry.get("label").asString()),
            fields(entry.get("required")), fields(entry.get("optional"))
        );
    }

    private static List<SchemaField> fields(JsonNode fields) {
        return fields.valueStream().map(
            field -> new SchemaField(
                WordingCatalog.carried().fieldIdentity(field.get("key").asString()),
                FieldShape.valueOf(enumName(field.get("shape").asString()))
            )
        ).toList();
    }

    private static FindingWording wording(String identifier) {
        return Stream.<FindingWording>concat(
            Arrays.stream(SourceCatalogMessage.values()), Arrays.stream(SourceLegalShapeMessage.values())
        ).filter(term -> term.id().equals(identifier)).findFirst()
            .orElseThrow(() -> new FailedRunException("Unknown source catalog wording: " + identifier));
    }

    private static String enumName(String identifier) {
        return identifier.replace('-', '_').toUpperCase(Locale.ROOT);
    }
}
