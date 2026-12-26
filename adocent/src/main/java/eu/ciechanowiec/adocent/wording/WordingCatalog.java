package eu.ciechanowiec.adocent.wording;

import com.networknt.schema.Error;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.DocumentTerm;
import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import eu.ciechanowiec.adocent.facts.term.SourceType;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The complete, immutable wording catalog shared by parsing, rules and conversion.
 *
 * <p>Recognition accepts either catalog language. Acceptance is a rule's decision, so a wrong-language
 * spelling cannot hide the meaning that another rule must still check.
 */
public final class WordingCatalog {

    private static final String DIRECTORY = "/reference/";

    private static final List<SourceFieldName> FIELDS = SourceFieldNames.all();

    private static final List<DocumentTerm> TERMS = Stream.concat(
        Stream.concat(FIELDS.stream(), Arrays.stream(SourceType.values())),
        Stream.concat(FixedTerms.all().stream(), LegalTerms.all().stream())
    ).toList();

    private static final WordingCatalog CARRIED = of(
        new CarriedResource(DIRECTORY + "wording.json").text(),
        new CarriedResource(DIRECTORY + "wording.schema.json").text()
    );

    private final Map<DocumentTerm, Map<Language, String>> words;

    /**
     * Validates catalog bytes before making any wording available.
     *
     * @param text   the JSON catalog
     * @param schema the JSON Schema
     */
    private WordingCatalog(String text, String schema) {
        JsonNode parsed = parsed(text);
        List<Error> errors = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
            .getSchema(schema).validate(parsed);
        if (!errors.isEmpty()) {
            throw new FailedRunException("The wording catalog does not match its schema: " + errors.getFirst());
        }
        JsonNode entries = parsed.get("terms");
        Set<String> identifiers = TERMS.stream().map(DocumentTerm::id).collect(Collectors.toUnmodifiableSet());
        if (!identifiers.equals(Set.copyOf(entries.propertyNames()))) {
            throw new FailedRunException("The wording catalog must contain exactly the declared concept identifiers");
        }
        this.words = TERMS.stream().collect(
            Collectors.toUnmodifiableMap(Function.identity(), term -> words(entries, term))
        );
        this.distinct(FIELDS);
        this.distinct(List.of(SourceType.values()));
        this.distinct(List.of(MarkerWording.STATUS_DRAFT, MarkerWording.STATUS_FINAL));
        this.agreeing();
    }

    /**
     * Reads complete catalog data through the same validation as the packaged copy.
     *
     * @param text   the JSON catalog
     * @param schema the JSON Schema
     * @return the validated catalog
     */
    static WordingCatalog of(String text, String schema) {
        return new WordingCatalog(text, schema);
    }

    /**
     * Gives the catalog validated once from the packaged resources.
     *
     * @return the shared catalog
     */
    public static WordingCatalog carried() {
        return CARRIED;
    }

    /**
     * Gives a concept's canonical spelling in one language.
     *
     * @param term     the concept
     * @param language the document language
     * @return its prescribed wording
     */
    public String text(DocumentTerm term, Language language) {
        return Optional.ofNullable(this.translations(term).get(language)).orElseThrow();
    }

    /**
     * Gives a message in one language with its placeholders filled.
     *
     * <p>Quoted wording and expected forms are arguments, so they reach the message as the document
     * writes them, whichever language the message is worded in.
     *
     * @param message   the message
     * @param language  the language of the checked text
     * @param arguments the values of the placeholders, in the order of the English wording
     * @return the worded message
     */
    public String formatted(DocumentTerm message, Language language, Object... arguments) {
        return this.text(message, language).formatted(arguments);
    }

    /**
     * Resolves an exact spelling against a context's concepts in both languages.
     *
     * @param terms   the concepts the context admits
     * @param written the original wording
     * @return the recognized concept, if any
     */
    public Optional<DocumentTerm> find(Collection<? extends DocumentTerm> terms, String written) {
        return terms.stream().filter(term -> this.translations(term).containsValue(written)).findFirst().map(
            DocumentTerm.class::cast
        );
    }

    /**
     * Resolves an exact source-field label without translating its value.
     *
     * @param written the original field label
     * @return the field identity
     */
    public Optional<SourceFieldName> field(String written) {
        return this.find(FIELDS, written).map(SourceFieldName.class::cast);
    }

    /**
     * Finds the field identity referenced by a source-record catalog entry.
     *
     * @param identifier the stable wording identifier
     * @return its source field
     */
    public SourceFieldName fieldIdentity(String identifier) {
        return FIELDS.stream().filter(field -> field.id().equals(identifier)).findFirst()
            .orElseThrow(() -> new FailedRunException("Unknown source field identity: " + identifier));
    }

    /**
     * Resolves an exact source-type value.
     *
     * @param written the original type value
     * @return the source type
     */
    public Optional<SourceType> type(String written) {
        return this.find(List.of(SourceType.values()), written).map(SourceType.class::cast);
    }

    /**
     * Recognizes a prescribed prefix at a word boundary, retaining its actual length.
     *
     * @param term    the prefix's concept
     * @param written the original text
     * @return the actual prefix, when present
     */
    public Optional<String> prefix(DocumentTerm term, String written) {
        return this.translations(term).values().stream()
            .filter(value -> written.startsWith(value) && boundary(written, value.length()))
            .findFirst();
    }

    private Map<Language, String> translations(DocumentTerm term) {
        return Optional.ofNullable(this.words.get(term)).orElseThrow();
    }

    private static boolean boundary(String written, int offset) {
        if (offset == written.length()) {
            return true;
        }
        boolean letter = Character.isLetterOrDigit(written.codePointAt(offset));
        boolean underscore = written.charAt(offset) == '_';
        return !letter && !underscore;
    }

    private static JsonNode parsed(String text) {
        JsonFactory factory = JsonFactory.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build();
        try {
            return JsonMapper.builder(factory).build().readTree(text);
        } catch (JacksonException exception) {
            throw new FailedRunException("The wording catalog is not readable JSON", exception);
        }
    }

    private static Map<Language, String> words(JsonNode entries, DocumentTerm term) {
        JsonNode entry = entries.get(term.id());
        return Arrays.stream(Language.values()).collect(
            Collectors.toUnmodifiableMap(Function.identity(), language -> entry.get(language.label()).asString())
        );
    }

    /*
     * Both languages fill the same arguments, so a message never drops the wording it quotes in one
     * language or asks for an argument the rule does not supply.
     */
    private void agreeing() {
        Optional<DocumentTerm> disagreeing = TERMS.stream().filter(
            term -> Arrays.stream(Language.values()).map(language -> new Placeholders(this.text(term, language)))
                .map(Placeholders::filled).distinct().count() > 1
        ).findFirst();
        if (disagreeing.isPresent()) {
            throw new FailedRunException(
                "The wording catalog gives '%s' different placeholders in each language"
                    .formatted(disagreeing.get().id())
            );
        }
    }

    private void distinct(Collection<? extends DocumentTerm> terms) {
        for (Language language : Language.values()) {
            Set<String> spellings = terms.stream().map(term -> this.text(term, language)).collect(Collectors.toSet());
            if (spellings.size() != terms.size()) {
                throw new FailedRunException(
                    "The wording catalog contains ambiguous spellings for " + language.label()
                );
            }
        }
        // Cross-language collisions are also ambiguous when they identify different concepts.
        Map<String, Set<DocumentTerm>> meanings = terms.stream().flatMap(
            term -> this.translations(term).values().stream().map(value -> Map.entry(value, term))
        ).collect(
            Collectors.groupingBy(Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toSet()))
        );
        if (meanings.values().stream().anyMatch(values -> values.size() > 1)) {
            throw new FailedRunException("The wording catalog gives one spelling to different concepts");
        }
    }
}
