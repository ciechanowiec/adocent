package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.DocumentBody;
import eu.ciechanowiec.adocent.api.DocumentReading;
import eu.ciechanowiec.adocent.api.RenderDiagnostic;
import java.util.List;

/**
 * The document a rule is handed, and what reading it yielded.
 */
record ReadingTypes() {

    List<Class<?>> types() {
        return List.of(Document.class, DocumentReading.class, RenderDiagnostic.class, DocumentBody.class);
    }
}
