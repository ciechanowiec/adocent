package eu.ciechanowiec.adocent.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/*
 * The API a rule author reads, held to the API the same JAR carries. The document states what no
 * class file keeps, which is a parameter name and an order a reader can follow, and every other part
 * of it is settled by the loaded classes, so a type or a member the two disagree about fails here
 * rather than reaching an author as a signature nothing implements.
 */
class CustomRuleApiTest {

    private static final String WRITTEN = new CustomRuleApi().text();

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
