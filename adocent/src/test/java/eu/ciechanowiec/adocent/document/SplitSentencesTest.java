package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

import eu.ciechanowiec.adocent.document.line.NodeSpan;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.prose.AttributeText;
import eu.ciechanowiec.adocent.document.prose.ProseContext;
import eu.ciechanowiec.adocent.document.prose.Sentences;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SplitSentencesTest {

    private static final String WRITTEN = "The pool grows. The queue drains.";

    private static final AttributeText NONE = new AttributeText(Map.of());

    /*
     * A stretch split again would come back as a list of its own, so the paragraph built the second
     * time holding the very list the first one holds is what shows the stretch was split once.
     */
    @Test
    void splitsAStretchOnceForEveryParagraphOneReadingBuildsOfIt(@TempDir Path workspace) {
        SourceFragment fragment = fragment(workspace);
        ProseContext context = reading(fragment);
        Paragraph first = context.paragraph(fragment);
        Paragraph again = context.paragraph(fragment);
        assertSame(first.sentences(), again.sentences());
        assertEquals(new Sentences(fragment, context).all(), first.sentences());
    }

    @Test
    void sharesWhatItSplitWithTheContextOfANarrowerStretchOfTheSameReading(@TempDir Path workspace) {
        SourceFragment fragment = fragment(workspace);
        ProseContext context = reading(fragment);
        ProseContext narrowed = context.within(new NodeSpan(fragment.source()));
        assertSame(context.paragraph(fragment).sentences(), narrowed.paragraph(fragment).sentences());
    }

    @Test
    void splitsAgainForAnotherReadingOfTheSameStretch(@TempDir Path workspace) {
        SourceFragment fragment = fragment(workspace);
        ProseContext first = reading(fragment);
        ProseContext second = reading(fragment);
        Paragraph read = first.paragraph(fragment);
        Paragraph other = second.paragraph(fragment);
        assertNotSame(read.sentences(), other.sentences());
        assertEquals(read.sentences(), other.sentences());
    }

    private static ProseContext reading(SourceFragment fragment) {
        return new ProseContext(new NodeSpan(fragment.source()), NONE, Language.ENGLISH);
    }

    private static SourceFragment fragment(Path workspace) {
        DocumentSource source = new Fixtures(workspace).sources(WRITTEN + "\n");
        return new SourceFragment(source, 1, 1, 1, WRITTEN.length());
    }
}
