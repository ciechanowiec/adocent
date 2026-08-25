package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.api.DocumentElement;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceClass;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.util.List;

/**
 * The sources as they were written, and the places in them that everything else points at.
 */
record SourceTypes() {

    List<Class<?>> types() {
        return List.of(
            DocumentElement.class,
            SourceSpan.class,
            SourceLine.class,
            SourceClass.class,
            DocumentSource.class
        );
    }
}
