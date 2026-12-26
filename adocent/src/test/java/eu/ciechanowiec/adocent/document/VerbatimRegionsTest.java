package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.line.VerbatimRegions;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Which lines of a document are read as carrying no wording of their own.
 *
 * <p>A delimiter is a run of four or more of one character, and how long the run is written carries
 * meaning: a block is nested inside a block of its own kind by drawing the outer one longer, and only
 * a run of exactly the opening length closes what it opened. Reading a run of exactly four alone
 * would leave the code of every longer listing block read as the prose of the document, which is
 * where a scanner of the sources would then report on it.
 */
class VerbatimRegionsTest {

    @Test
    void readsALongerRunOfOneCharacterAsADelimiter(@TempDir Path root) {
        assertEquals(
            Set.of(3, 4, 5),
            regions(
                root,
                """
                    Wording before the block.

                    -----
                    int answer = 42;
                    -----

                    Wording after the block.
                    """
            )
        );
    }

    @Test
    void readsABlockNestedInsideALongerBlockOfItsOwnKind(@TempDir Path root) {
        assertEquals(
            Set.of(1, 2, 3, 4, 5),
            regions(
                root,
                """
                    -----
                    ----
                    int answer = 42;
                    ----
                    -----
                    Wording after the block.
                    """
            )
        );
    }

    @Test
    void readsARunShorterThanADelimiterAsWording(@TempDir Path root) {
        assertEquals(
            Set.of(),
            regions(
                root,
                """
                    ---
                    Wording between two runs of three.
                    ---
                    """
            )
        );
    }

    /*
     * A block opened at one length stays open through a run of any other length, so the run that ends
     * it is the one written exactly as the run that began it. Ending a block on any run at all would
     * make the longer run inside this one close the outer block and read its remaining code as wording.
     */
    @Test
    void readsABlockAsClosedOnlyByTheRunThatOpenedIt(@TempDir Path root) {
        assertEquals(
            Set.of(1, 2, 3, 4, 5),
            regions(
                root,
                """
                    ----
                    int answer = 42;
                    -----
                    int other = 43;
                    ----
                    Wording after the block.
                    """
            )
        );
    }

    @Test
    void readsAMixedRunOfCharactersAsWording(@TempDir Path root) {
        assertEquals(
            Set.of(),
            regions(
                root,
                """
                    --.-
                    Wording between two mixed runs.
                    --.-
                    """
            )
        );
    }

    /*
     * A fenced code block opens with three backticks, which a language may follow, and closes with
     * three backticks alone, so a line opening with three backticks and a language inside it closes
     * nothing.
     */
    @Test
    void readsAFencedCodeBlockAsVerbatim(@TempDir Path root) {
        assertEquals(
            Set.of(3, 4, 5, 6, 7),
            regions(
                root,
                """
                    Wording before the fence.

                    ```bash
                    docker rm container(s)
                    ```text
                    docker ps
                    ```

                    Wording after the fence.
                    """
            )
        );
    }

    @Test
    void readsABareFenceAsVerbatim(@TempDir Path root) {
        assertEquals(Set.of(1, 2, 3), regions(root, "```\ndocker ps -- all\n```\nWording after the fence.\n"));
    }

    /*
     * A fourth backtick opens nothing, as Asciidoctor reads it, so the lines around four backticks
     * stay wording. A fence is read only where the reading is asked for backticks.
     */
    @Test
    void readsFourBackticksAndAnUnaskedFenceAsWording(@TempDir Path root) {
        assertEquals(Set.of(), regions(root, "````\nWording between two runs of four.\n````\n"));
        assertEquals(
            Set.of(),
            new VerbatimRegions(new Fixtures(root).sources("```\ndocker ps\n```\n"), Set.of('-')).lines()
        );
    }

    private static Set<Integer> regions(Path root, CharSequence text) {
        return new VerbatimRegions(new Fixtures(root).sources(text)).lines();
    }
}
