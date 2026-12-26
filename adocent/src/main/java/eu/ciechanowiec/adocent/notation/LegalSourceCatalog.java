package eu.ciechanowiec.adocent.notation;

import eu.ciechanowiec.adocent.facts.term.LegalValue;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.List;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.JsonNode;

/**
 * The closed legal-source contract shared by source records and Polish prose rules.
 */
@UtilityClass
public final class LegalSourceCatalog {

    private static final JsonNode CATALOG = new CarriedJson("source-records").parsed();

    private static final List<CourtRepertory> REPERTORIES = CATALOG.get("repertories").valueStream()
        .map(CourtRepertory::new).toList();

    private static final Pattern ADMINISTRATIVE_REFERENCE = Pattern.compile(
        CATALOG.get("administrativeReference").get("pattern").asString()
    );

    /**
     * Gives the full hierarchy of legal forms.
     *
     * @return every declared form
     */
    public static List<LegalForm> forms() {
        return CATALOG.get("legalForms").valueStream().map(LegalForm::new).toList();
    }

    /**
     * Gives proper title heads, separate from the forms of legal acts.
     *
     * @return the closed title-head list
     */
    public static List<String> titleHeads() {
        return CATALOG.get("titleHeads").valueStream().map(JsonNode::asString).toList();
    }

    /**
     * Gives recognized promulgation journals.
     *
     * @return the journal grammars
     */
    public static List<LegalJournal> journals() {
        return CATALOG.get("journals").valueStream().map(LegalJournal::new).toList();
    }

    /**
     * Gives officially documented signature families.
     *
     * @return the repertory grammars
     */
    public static List<CourtRepertory> repertories() {
        return List.copyOf(REPERTORIES);
    }

    /**
     * Gives the courts written by an abbreviation, each with the full name it stands for.
     *
     * @return the closed abbreviation list, in catalog order
     */
    public static List<CourtAbbreviation> courtAbbreviations() {
        return CATALOG.get("courtAbbreviations").valueStream().map(
            entry -> new CourtAbbreviation(entry.get("abbreviation").asString(), entry.get("name").asString())
        ).toList();
    }

    /**
     * Gives the controlled values belonging to a legal field shape.
     *
     * @param shape the declared shape identity
     * @return its stable wording identities
     */
    public static List<LegalValue> values(String shape) {
        return CATALOG.get("shapes").get(shape).get("values").valueStream()
            .map(value -> new LegalValue(value.asString())).toList();
    }

    /**
     * Gives the controlled values of every legal field shape that declares them.
     *
     * @return the stable wording identities, shape after shape in catalog order
     */
    public static List<LegalValue> values() {
        return CATALOG.get("shapes").valueStream().filter(shape -> shape.has("values"))
            .flatMap(shape -> shape.get("values").valueStream())
            .map(value -> new LegalValue(value.asString())).toList();
    }

    /**
     * Gives a catalog-defined identifier grammar.
     *
     * @param shape the identifier's field shape
     * @return its complete pattern
     */
    public static Pattern identifier(String shape) {
        return Pattern.compile(CATALOG.get("shapes").get(shape).get("pattern").asString());
    }

    /**
     * Gives the pattern identifying an EU act number in a generic source record.
     *
     * @return the act-number grammar
     */
    public static Pattern euActNumber() {
        return Pattern.compile(CATALOG.get("euActNumber").get("pattern").asString());
    }

    /**
     * Gives the pattern identifying an authority's file mark, whose unit symbol holds a capital letter.
     *
     * @return the file-mark grammar
     */
    public static Pattern administrativeReference() {
        return ADMINISTRATIVE_REFERENCE;
    }

    /**
     * Gives the prohibited ruling database and report-series notation.
     *
     * @return the shared pattern used in records and prose
     */
    public static Pattern rulingReferences() {
        return Pattern.compile(CATALOG.get("rulingReferences").get("pattern").asString());
    }

    /**
     * Gives conditional source requirements.
     *
     * @return the declared conditions
     */
    public static List<LegalRequirement> requirements() {
        return CATALOG.get("conditions").valueStream().map(
            entry -> new LegalRequirement(
                entry.get("type").asString(), entry.get("field").asString(),
                new LegalValue(entry.get("value").asString()),
                entry.get("extraRequired").valueStream().map(JsonNode::asString).toList()
            )
        ).toList();
    }
}
