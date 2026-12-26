package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Section;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.net.URL;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/**
 * The rule lists of the review skill name the sections of both writing guidelines, and every rule of
 * the guidelines is either reviewed or set aside for a stated reason.
 */
class ReviewRulesContractTest {

    private static final JsonNode CATALOG = new CarriedJson("review-rules").parsed();

    private static final List<String> GROUPS = List.of("checks", "procedures", "notListed");

    private static final String ENGLISH = "en";

    private static final String POLISH = "pl";

    private static final String GUIDELINE = "README-guideline-writing";

    private static final String LINT_COVERAGE = "Built-in lint rules check parts of it.";

    private static final Map<String, Language> LANGUAGES = Map.of(ENGLISH, Language.ENGLISH, POLISH, Language.POLISH);

    private static final Map<String, Document> GUIDELINES = LANGUAGES.keySet().stream()
        .collect(Collectors.toUnmodifiableMap(language -> language, ReviewRulesContractTest::parsed));

    /*
     * Reads the guideline the JAR carries where the build placed it, so the test reads the bytes
     * initialization writes rather than a copy made for the occasion.
     */
    @SneakyThrows
    private static Document parsed(String language) {
        URL resource = Optional.ofNullable(
            ReviewRulesContractTest.class.getResource("/initialization/" + guidelineName(language))
        ).orElseThrow();
        Path input = Path.of(resource.toURI());
        ProjectRepository repository = new ProjectRepository(Optional.ofNullable(input.getParent()).orElseThrow());
        return new DocumentParse(
            repository, repository.required(input), Optional.ofNullable(LANGUAGES.get(language)).orElseThrow()
        ).parsed().document();
    }

    private static Document guideline(String language) {
        return Optional.ofNullable(GUIDELINES.get(language)).orElseThrow();
    }

    private static String guidelineName(String language) {
        return ENGLISH.equals(language) ? GUIDELINE + ".adoc" : GUIDELINE + "." + language + ".adoc";
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, POLISH})
    void marksASectionHeadingWithEveryCatalogAnchor(String language) {
        Set<String> headed = anchored(language).stream().map(ReviewRulesContractTest::id)
            .collect(Collectors.toSet());
        anchors(language).forEach(anchor -> assertTrue(headed.contains(anchor), anchor));
    }

    @Test
    void pairsTheSameSectionInBothLanguages() {
        assertEquals(levels(ENGLISH), levels(POLISH));
        entries().forEach(
            entry -> assertEquals(positions(entry, ENGLISH), positions(entry, POLISH), entry.toString())
        );
    }

    private static List<Integer> levels(String language) {
        return anchored(language).stream().map(Section::level).toList();
    }

    private static List<Integer> positions(JsonNode entry, String language) {
        List<String> ids = ids(language);
        return strings(entry.required(language)).stream().map(ids::indexOf).toList();
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, POLISH})
    void classifiesEveryRuleSectionExactlyOnce(String language) {
        Set<String> rules = anchored(language).stream().filter(section -> section.subsections().isEmpty())
            .map(ReviewRulesContractTest::id).collect(Collectors.toSet());
        List<String> classified = anchors(language).toList();
        assertEquals(rules, Set.copyOf(classified));
        assertEquals(classified.size(), Set.copyOf(classified).size());
    }

    @Test
    void givesEveryUnlistedRuleAReason() {
        CATALOG.required("notListed").valueStream()
            .forEach(entry -> assertFalse(entry.required("reason").asString().isBlank(), entry.toString()));
    }

    @Test
    void namesLintCoverageExactlyWhereBuiltInRulesReferToTheRule() {
        Document english = guideline(ENGLISH);
        Set<String> covered = new CarriedJson("built-in-rules").parsed().valueStream()
            .map(rule -> rule.required("reference").asString())
            .filter(reference -> reference.startsWith(GUIDELINE + ".adoc#"))
            .map(reference -> reference.substring(reference.indexOf('#') + 1))
            .map(anchor -> containing(english, anchor))
            .collect(Collectors.toSet());
        for (JsonNode entry : CATALOG.required("notListed")) {
            String rule = entry.required(ENGLISH).get(0).asString();
            boolean claimed = entry.required("reason").asString().contains(LINT_COVERAGE);
            boolean claimable = entry.required("reason").asString().startsWith("Outside the default review.");
            if (claimable) {
                assertEquals(covered.contains(rule), claimed, rule);
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, POLISH})
    void listsChecksInGuidelineOrder(String language) {
        List<String> ids = ids(language);
        List<Integer> positions = CATALOG.required("checks").valueStream()
            .flatMap(entry -> strings(entry.required(language)).stream()).map(ids::indexOf).toList();
        assertEquals(positions.stream().sorted().distinct().toList(), positions);
    }

    @ParameterizedTest
    @ValueSource(strings = {ENGLISH, POLISH})
    void listsProceduresFromTheFinalReviewInGuidelineOrder(String language) {
        List<String> procedures = CATALOG.required("procedures").valueStream()
            .flatMap(entry -> strings(entry.required(language)).stream()).toList();
        String finalReview = anchored(language).get(ids(ENGLISH).indexOf("final-review")).anchor().map(Anchor::id)
            .orElseThrow();
        List<String> reviews = guideline(language).sections().stream()
            .filter(section -> section.anchor().map(Anchor::id).filter(finalReview::equals).isPresent())
            .findFirst().orElseThrow().subsections().stream().map(ReviewRulesContractTest::id).toList();
        assertEquals(reviews.stream().filter(procedures::contains).toList(), procedures);
    }

    /*
     * The sections whose anchor stands on the line directly above their heading, in the order the
     * guideline writes them, which is the order both guidelines share.
     */
    private static List<Section> anchored(String language) {
        return guideline(language).sections().stream().filter(ReviewRulesContractTest::headed).toList();
    }

    private static boolean headed(Section section) {
        return section.anchor().filter(anchor -> anchor.span().startLine() + 1 == section.span().startLine())
            .isPresent();
    }

    private static List<String> ids(String language) {
        return anchored(language).stream().map(ReviewRulesContractTest::id).toList();
    }

    /*
     * Names the section an anchor belongs to: the section it heads, or else the last section that
     * begins before it.
     */
    private static String containing(Document guideline, String anchor) {
        int line = guideline.markup().anchors().stream().filter(candidate -> candidate.id().equals(anchor))
            .findFirst().orElseThrow().span().startLine();
        List<Section> before = guideline.sections().stream().filter(section -> section.span().startLine() <= line + 1)
            .toList();
        return id(before.getLast());
    }

    private static Stream<String> anchors(String language) {
        return entries().stream().flatMap(entry -> strings(entry.required(language)).stream());
    }

    private static List<JsonNode> entries() {
        return GROUPS.stream().flatMap(group -> CATALOG.required(group).valueStream()).toList();
    }

    private static List<String> strings(JsonNode array) {
        return array.valueStream().map(JsonNode::asString).toList();
    }

    private static String id(Section section) {
        return section.anchor().map(Anchor::id).orElse("");
    }
}
