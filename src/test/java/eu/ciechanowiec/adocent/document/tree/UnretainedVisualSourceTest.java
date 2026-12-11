package eu.ciechanowiec.adocent.document.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.document.line.SourceContexts;
import eu.ciechanowiec.adocent.document.prose.AttributeText;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.ast.StructuralNode;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A real parser include does not grant source ownership when its expanded content was not retained.
 */
class UnretainedVisualSourceTest {

    @ParameterizedTest
    @ValueSource(strings = {"image::gate.svg[Map]", "\n\nimage::gate.svg[Map]"})
    @SneakyThrows
    void leavesAnUnretainedIncludeOccurrenceUnassessed(String included, @TempDir Path root) {
        Files.writeString(root.resolve("included.adoc"), included);
        String original = "include::included.adoc[]";
        Options options = Options.builder().safe(SafeMode.SAFE).baseDir(root.toFile()).sourcemap(true).build();
        StructuralNode parsed = new AsciidoctorEngine().loaded(original, options, new ArrayList<>());
        StructuralNode image = new NodeTree(parsed).all().stream().filter(node -> "image".equals(node.getContext()))
            .findFirst().orElseThrow();
        DocumentSource retained = new DocumentSource(List.of(new SourceLine(Path.of("parent.adoc"), 1, original)));
        ProseContext context = new ProseContext(new NodeSpan(retained), new AttributeText(Map.of()), Language.ENGLISH);
        assertEquals(Optional.empty(), new NativeVisuals(image, context, new SourceContexts(retained).lines()).read());
    }
}
