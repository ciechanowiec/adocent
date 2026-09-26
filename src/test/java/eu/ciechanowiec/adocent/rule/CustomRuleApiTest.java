package eu.ciechanowiec.adocent.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

/*
 * The API a rule author reads, held to the API the same JAR carries. The document states what no
 * class file keeps, which is a parameter name and an order a reader can follow, and every other part
 * of it is settled by the loaded classes, so a type or a member the two disagree about fails here
 * rather than reaching an author as a signature nothing implements.
 */
class CustomRuleApiTest {

    private static final String WRITTEN = new CustomRuleApi().text();

    private static final String SPECIFICATION = "README.adoc";

    private static final String DOCUMENT_TABLE = "[[custom-rule-document]]";

    private static final String TABLE = "|===";

    private static final Pattern TABULATED_TYPE = Pattern.compile("^\\|`([A-Z][A-Za-z]*)` \\|.+$");

    private static final Pattern DECLARED_TYPE = Pattern.compile(
        "^public (?:sealed )?(?:final )?(?:interface|record|enum|class) ([A-Z][A-Za-z]*)"
    );

    /*
     * The types the section states in its prose instead of its table, because a rule declares each of
     * them rather than reads the document through it.
     */
    private static final Set<String> STATED_IN_PROSE = Set.of(
        "Rule", "RuleDescriptor", "RuleId", "Language", "Severity", "Finding"
    );

    @Test
    void declaresEveryTypeTheApiPackageExposes() {
        Set<String> declared = new WrittenApi().types().keySet();
        Set<String> exposed = new ReflectedApi().types().keySet();
        assertEquals(Set.of(), difference(exposed, declared));
    }

    @Test
    void declaresOfEveryExposedTypeTheMembersItDeclares() {
        Set<String> declared = stated(new WrittenApi().types());
        Set<String> exposed = stated(new ReflectedApi().types());
        assertEquals(Set.of(), difference(exposed, declared));
    }

    @Test
    void writesTheDeclarationOfEveryExposedTypeAndOneExample() {
        assertTrue(WRITTEN.contains(new WrittenApi().text()));
        assertTrue(WRITTEN.contains("public final class PartyNaming implements Rule {"));
    }

    /*
     * The declarations say what a type is but not what it means, so every type is described in the
     * comment lines above it and every record component is named there with its meaning.
     */
    @Test
    void describesEveryTypeAndEveryRecordComponent() {
        assertEquals(Set.of(), new WrittenApi().undescribed());
    }

    @Test
    void statesWhatFindingAtAcceptsAndHowColumnsAreCounted() {
        assertTrue(WRITTEN.contains("// Anything Finding.at accepts: Anchor,"));
        assertTrue(WRITTEN.contains("ends are inclusive"));
    }

    @Test
    void namesEveryParameterOfEveryDeclaredMember() {
        assertTrue(WRITTEN.contains("List<Finding> check(Document document);"));
        assertFalse(WRITTEN.contains("arg0"));
    }

    @Test
    void namesNoTypeOfAnEngineTheApiHides() {
        assertFalse(WRITTEN.contains("org.asciidoctor"));
        assertFalse(WRITTEN.contains("org.languagetool"));
    }

    /*
     * The table a rule author navigates the document by, held to the API the author compiles against.
     * The table is the only place the specification names these types, so a grouping the API
     * introduces and the table keeps quiet about fails here rather than reaching an author as a call
     * that does not compile. The test reads the specification itself rather than a copy of it.
     */
    @Test
    void tabulatesEveryTypeTheApiExposesForReadingTheDocument() {
        Set<String> exposed = new WrittenApi().types().keySet().stream()
            .map(CustomRuleApiTest::declared)
            .filter(type -> !STATED_IN_PROSE.contains(type))
            .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(exposed, tabulated());
    }

    /*
     * The type each row of the table names. The order the rows are written in is the reader's, not
     * the API's, so it is dropped here and only the set of the types is held to anything.
     */
    @SneakyThrows
    private static Set<String> tabulated() {
        List<String> lines = Files.readAllLines(Path.of("").toAbsolutePath().resolve(SPECIFICATION));
        int marker = lines.indexOf(DOCUMENT_TABLE);
        int opening = lines.subList(marker, lines.size()).indexOf(TABLE) + marker;
        int closing = lines.subList(opening + 1, lines.size()).indexOf(TABLE) + opening + 1;
        return lines.subList(opening + 1, closing).stream()
            .map(TABULATED_TYPE::matcher)
            .filter(Matcher::matches)
            .map(matcher -> matcher.group(1))
            .collect(Collectors.toCollection(TreeSet::new));
    }

    /*
     * The name a written declaration gives the type it declares. A header of another shape is given
     * back whole, so that a failure shows the header nothing was read out of.
     */
    private static String declared(String header) {
        Matcher matcher = DECLARED_TYPE.matcher(header);
        return matcher.find() ? matcher.group(1) : header;
    }

    /*
     * Every member under the type that declares it, as one line, so that a failure names the members
     * the two sides disagree about instead of printing both APIs whole.
     */
    private static Set<String> stated(Map<String, Set<String>> types) {
        return types.entrySet().stream()
            .flatMap(type -> type.getValue().stream().map(member -> "%s :: %s".formatted(type.getKey(), member)))
            .collect(Collectors.toUnmodifiableSet());
    }

    private static Set<String> difference(Collection<String> exposed, Collection<String> declared) {
        return Stream.concat(
            exposed.stream().filter(line -> !declared.contains(line)).map("only the classes state %s"::formatted),
            declared.stream().filter(line -> !exposed.contains(line)).map("only the document states %s"::formatted)
        ).collect(Collectors.toCollection(TreeSet::new));
    }
}
