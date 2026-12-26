package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.prose.AttributeText;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.document.prose.Sentences;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Sentence;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import lombok.experimental.UtilityClass;

/**
 * A two-sentence fixture whose wording and physical source positions are checked together.
 */
@UtilityClass
final class SentencePair {

    static List<Sentence> assertSplit(Language language, String first, String second, Path workspace) {
        String written = first + " " + second;
        DocumentSource source = new Fixtures(workspace).sources(written);
        SourceFragment fragment = new SourceFragment(source, 1, 1, 1, written.length());
        ProseContext context = new ProseContext(new NodeSpan(source), new AttributeText(Map.of()), language);
        List<Sentence> found = new Sentences(fragment, context).all();
        assertEquals(List.of(first, second), found.stream().map(Sentence::text).toList());
        return found;
    }
}
