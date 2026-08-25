package eu.ciechanowiec.adocent.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;

/*
 * The API the rule command writes, checked against the package it claims to describe. The surface is
 * written out by hand, so the one thing that can go wrong is a type of the package being left out of
 * it, and that is what this asks about.
 */
class ApiSurfaceTest {

    private static final Path SOURCES = Path.of("src/main/java/eu/ciechanowiec/adocent/api");

    private static final String SUFFIX = ".java";

    private static final String PACKAGE = "package-info";

    @Test
    void exposesEveryTypeOfThePublicApiPackage() {
        assertEquals(declared(), exposed());
    }

    @Test
    void writesTheDeclarationOfEveryExposedType() {
        String written = new CustomRuleApi().text();
        assertTrue(exposed().stream().allMatch(name -> declares(written, name)), written);
    }

    @Test
    void namesNoTypeOfAnEngineTheApiHides() {
        String written = new CustomRuleApi().text();
        assertTrue(written.lines().noneMatch(line -> line.contains("org.asciidoctor")));
        assertTrue(written.lines().noneMatch(line -> line.contains("org.languagetool")));
    }

    private static boolean declares(CharSequence written, String name) {
        return Pattern.compile("\\b" + name + "\\b").matcher(written).find();
    }

    private static List<String> exposed() {
        return new ApiSurface().types().stream().map(Class::getSimpleName).sorted().toList();
    }

    @SneakyThrows
    private static List<String> declared() {
        try (Stream<Path> listed = Files.list(SOURCES)) {
            return listed.map(source -> source.getFileName().toString())
                .filter(name -> name.endsWith(SUFFIX))
                .map(name -> name.substring(0, name.length() - SUFFIX.length()))
                .filter(name -> !PACKAGE.equals(name))
                .sorted()
                .toList();
        }
    }
}
