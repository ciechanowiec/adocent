package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Overreach signals supported collectively by adjacent citations.
 */
class OverreachSegmentTest {

    @Test
    void combinesEveryQuoteAttachedToTheClaim(@TempDir Path workspace) {
        String line = "All tenants keep every record."
            + "footnote:tenants[<<policy>>, scope: \"+all tenants+\".]"
            + "footnote:records[<<storage>>, scope: \"+every record+\".]";
        String document = "= Notes%n%n%s%n".formatted(line);
        List<String> raised = new CitationWorkspace(workspace).raised(document, new Overreach());
        assertEquals(List.of(), raised);
    }
}
