package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.container.RuntimeSupply;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.ShownPath;
import eu.ciechanowiec.adocent.watch.BrowserOpening;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/*
 * What a request needs decides where it runs once a copy of adocent supplies part of what the image
 * does, so each statement is read here rather than left to be found out by the run that crosses
 * without it. Every request reached here is built as the command line builds it, and none of them is
 * performed.
 */
class RequestNeedsTest {

    private static final SafePath DOCUMENT = new SafePath(Path.of("README.adoc"));

    private static final ShownPath SHOWN = ShownPath.here();

    @Test
    void lintsWithTheLibrariesTheModelsAndTheSourceToolsAndConvertsNothing() {
        assertEquals(
            Set.of(
                RuntimeSupply.DOCUMENT_LIBRARIES, RuntimeSupply.RECOGNITION_MODELS, RuntimeSupply.SOURCE_TOOLS,
                RuntimeSupply.ISOLATION
            ),
            new LintRequest(DOCUMENT, false, SHOWN).needs()
        );
    }

    @Test
    void convertsWithTheLibrariesAndTheConversionToolsAndReadsNoSource() {
        Set<RuntimeSupply> needs = ConvertRequest.of(DOCUMENT, List.of("pdf"), SHOWN).needs();
        assertEquals(
            Set.of(RuntimeSupply.DOCUMENT_LIBRARIES, RuntimeSupply.CONVERSION_TOOLS, RuntimeSupply.ISOLATION), needs
        );
    }

    @Test
    void listsTheRulesWithTheLibrariesAlone() {
        assertEquals(
            Set.of(RuntimeSupply.DOCUMENT_LIBRARIES, RuntimeSupply.ISOLATION), new RulesRequest(false).needs()
        );
    }

    /*
     * The container the preview starts lints the document on every saved change, so whatever a lint
     * comes to need, the preview needs as well.
     */
    @Test
    void previewsWithWhatALintNeeds() {
        WatchRequest watch = new WatchRequest(
            DOCUMENT, SHOWN, InputStream.nullInputStream(), new BrowserOpening(List.of(), "")
        );
        assertEquals(new LintRequest(DOCUMENT, false, SHOWN).needs(), watch.needs());
    }

    /*
     * A run reaching a network or a file outside its repository is what no supply makes up for, so
     * every request that crosses needs isolation whatever else it needs.
     */
    @Test
    void needsIsolationForEveryRequestThatCrosses() {
        List<CommandRequest> crossing = List.of(
            new LintRequest(DOCUMENT, true, SHOWN),
            ConvertRequest.of(DOCUMENT, List.of("html"), SHOWN),
            new RulesRequest(true),
            new WatchRequest(DOCUMENT, SHOWN, InputStream.nullInputStream(), new BrowserOpening(List.of(), ""))
        );
        crossing.forEach(request -> assertTrue(request.needs().contains(RuntimeSupply.ISOLATION), request::label));
    }

    /*
     * A request that states nothing keeps crossing for the whole of the image, which is the safe
     * reading of a request added without a thought for what it needs.
     */
    @Test
    void needsTheWholeImageWhereARequestStatesNothing() {
        CommandRequest unstated = new InitRequest();
        assertEquals(EnumSet.allOf(RuntimeSupply.class), unstated.needs());
    }
}
