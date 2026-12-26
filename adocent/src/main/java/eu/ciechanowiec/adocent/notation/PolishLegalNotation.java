package eu.ciechanowiec.adocent.notation;

import eu.ciechanowiec.adocent.facts.term.LegalProseWording;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import tools.jackson.databind.JsonNode;

/**
 * The bundled vocabulary of Polish legal notation, shared with the manual.
 */
@UtilityClass
public final class PolishLegalNotation {

    private static final JsonNode CATALOG = new CarriedJson("polish-legal-notation").parsed();

    /**
     * Gives the labels that introduce a legal unit identifier.
     *
     * @return the unit labels, including their punctuation
     */
    public static List<String> unitKeywords() {
        return CATALOG.get("units").valueStream().map(unit -> unit.get("keyword").asString()).toList();
    }

    /**
     * Gives the labels that introduce a legal unit identifier, together with their rejected spellings.
     *
     * @return the unit labels and the rejected forms that still identify a unit, such as a full word,
     *         with every form of the recital
     */
    public static List<String> unitLabels() {
        Stream<String> statutory = CATALOG.get("units").valueStream().flatMap(
            unit -> Stream.concat(
                Stream.of(unit.get("keyword").asString()),
                Optional.ofNullable(unit.get("rejected")).stream().flatMap(JsonNode::valueStream)
                    .map(form -> form.get("form").asString())
            )
        );
        LegalUnit recital = LegalRecital.unit();
        return Stream.of(statutory, Stream.of(recital.keyword()), recital.forms().stream()).flatMap(labels -> labels)
            .toList();
    }

    /**
     * Gives the words that continue a list governed by a unit label.
     *
     * @return the conjunctions accepted in English and Polish prose
     */
    public static List<String> listJoins() {
        return CATALOG.get("unitPhrases").get("listJoins").valueStream().map(JsonNode::asString).toList();
    }

    /**
     * Gives the statutory hierarchy, leaving page and publication labels outside that hierarchy.
     *
     * @return the units in the order a reference writes them
     */
    public static List<LegalUnit> units() {
        return CATALOG.get("units").valueStream().filter(unit -> unit.has("order"))
            .map(PolishLegalNotation::unit).sorted(Comparator.comparingInt(LegalUnit::order)).toList();
    }

    private static LegalUnit unit(JsonNode entry) {
        JsonNode rejected = entry.get("rejected");
        return new LegalUnit(
            entry.get("keyword").asString(), entry.get("order").asInt(), entry.get("designation").asString(),
            rejected.valueStream().map(
                form -> new RejectedUnitForm(
                    form.get("form").asString(), form.get("canonical").asString(), form.get("context").asString()
                )
            ).toList()
        );
    }

    /**
     * Gives the accepted designation grammar for a catalog kind.
     *
     * @param kind the designation kind a statutory unit declares
     * @return the complete designation pattern
     */
    public static String designationPattern(String kind) {
        return CATALOG.get("designations").get(kind).get("pattern").asString().replace("{ordinal}", ordinalPattern());
    }

    /**
     * Gives an author-facing example of a designation.
     *
     * @param kind the designation kind a statutory unit declares
     * @return the catalog's symbolic example
     */
    public static String designationExample(String kind) {
        return CATALOG.get("designations").get(kind).get("example").asString();
    }

    /**
     * Gives the closed grammar of simple ordinals and a tens word followed by a units word.
     *
     * @return the pattern for a written ordinal designation
     */
    public static String ordinalPattern() {
        JsonNode ordinals = CATALOG.get("ordinals");
        String ones = alternatives(ordinals.get("ones").valueStream().map(JsonNode::asString).toList());
        String standalone = alternatives(ordinals.get("standalone").valueStream().map(JsonNode::asString).toList());
        String tens = alternatives(ordinals.get("tens").valueStream().map(JsonNode::asString).toList());
        return "(?:" + ones + "|" + standalone + "|" + tens + "(?:\\s+" + ones + ")?)";
    }

    /**
     * Gives rejected open-ended phrases and the instruction that replaces them.
     *
     * @return the rejected phrases within a legal reference
     */
    public static List<RejectedUnitPhrase> rejectedPhrases() {
        return CATALOG.get("unitPhrases").get("rejected").valueStream().map(
            phrase -> new RejectedUnitPhrase(
                phrase.get("form").asString(), LegalProseWording.identified(phrase.get("reason").asString())
            )
        ).toList();
    }

    /**
     * Gives the statutory company-form abbreviations, whose dotted letters do not name acts.
     *
     * @return the canonical company forms
     */
    public static List<String> companyAbbreviations() {
        return companyForms().stream().map(CompanyForm::abbreviation).toList();
    }

    /**
     * Gives company spellings together with their statutory bases and rejected alternatives.
     *
     * @return the closed statutory company vocabulary
     */
    public static List<CompanyForm> companyForms() {
        return CATALOG.get("companyForms").valueStream().map(
            entry -> new CompanyForm(
                entry.get("abbreviation").asString(), entry.get("form").asString(), entry.get("basis").asString(),
                entry.get("rejected").valueStream().map(JsonNode::asString).toList()
            )
        ).toList();
    }

    /**
     * Gives the ordinary abbreviations that complete a height, year or age rather than name an act.
     *
     * @return the abbreviations with the value each one follows
     */
    public static List<QuantityAbbreviation> quantityAbbreviations() {
        return CATALOG.get("quantityAbbreviations").valueStream().map(
            entry -> new QuantityAbbreviation(entry.get("abbreviation").asString(), entry.get("quantity").asString())
        ).toList();
    }

    /**
     * Gives the closed list of acts that every reference names by an established name.
     *
     * @return the established names with their titles, introductions and rejected variants
     */
    public static List<EstablishedAct> establishedActs() {
        return CATALOG.get("establishedActs").valueStream().map(
            entry -> new EstablishedAct(
                entry.get("name").asString(), entry.get("title").asString(),
                "after-title".equals(entry.get("introduction").asString()), entry.get("letters").asString(),
                Optional.ofNullable(entry.get("identifier")).map(JsonNode::asString),
                entry.get("rejectedQualifiers").valueStream().map(JsonNode::asString).toList()
            )
        ).toList();
    }

    /**
     * Gives rejected introduction grammars with a placeholder for the introduced name.
     *
     * @return patterns containing the literal placeholder {short}
     */
    public static List<String> introductionPatterns() {
        return CATALOG.get("introductions").get("rejected").valueStream()
            .map(form -> form.get("pattern").asString()).toList();
    }

    /**
     * Gives the grammar of capitalized defined names, without abbreviation letter matching.
     *
     * @return the catalog's short-name pattern
     */
    public static String definedTermPattern() {
        return CATALOG.get("introductions").get("definedTermPattern").asString();
    }

    /**
     * Gives the closed list of Latin expressions and English loans with their Polish meanings.
     *
     * @return replacements with stable wording references for contextual notes
     */
    public static List<LegalReplacement> replacements() {
        return CATALOG.get("replacements").valueStream().map(
            entry -> new LegalReplacement(
                entry.get("source").asString(), entry.get("replacement").asString(),
                Optional.ofNullable(entry.get("note")).map(JsonNode::asString).map(LegalProseWording::identified)
            )
        ).toList();
    }

    /**
     * Gives rejected journal shorthand with stable reasons and any literal correction.
     *
     * @return the closed promulgation phrase list
     */
    public static List<PromulgationPhrase> promulgationPhrases() {
        return CATALOG.get("promulgationPhrases").valueStream().map(
            entry -> new PromulgationPhrase(
                entry.get("form").asString(), LegalProseWording.identified(entry.get("reason").asString()),
                Optional.ofNullable(entry.get("canonical")).map(JsonNode::asString)
            )
        ).toList();
    }

    /**
     * Gives the marginal-number labels rejected in Polish prose and citation locators.
     *
     * @return the literal spellings, without case folding
     */
    public static List<String> rejectedLocators() {
        return CATALOG.get("rejectedLocators").valueStream().map(JsonNode::asString).toList();
    }

    /**
     * Gives redundant Polish lead-ins and the short preposition that replaces each one.
     *
     * @return the closed date introduction vocabulary
     */
    public static List<DateLeadInForm> dateLeadIns() {
        return CATALOG.get("dateLeadIns").valueStream().map(
            entry -> new DateLeadInForm(entry.get("form").asString(), entry.get("canonical").asString())
        ).toList();
    }

    /**
     * Quotes literal catalog entries for use in a matching pattern.
     *
     * @param words the literal alternatives
     * @return a grouped pattern with no case folding
     */
    public static String alternatives(List<String> words) {
        return words.stream().map(Pattern::quote).collect(Collectors.joining("|", "(?:", ")"));
    }
}
