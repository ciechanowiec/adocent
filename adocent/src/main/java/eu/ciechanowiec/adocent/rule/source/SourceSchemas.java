package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * Checks of the identity and wording of source records.
 *
 * @param repository the document repository
 */
record SourceSchemas(ProjectRepository repository) {

    List<BuiltInCheck> all() {
        return List.of(
            new SourceWording(), new ClassSchema(this.repository()), new FieldSchema(this.repository()),
            new StatusRequired(this.repository()), new TypeSchema(this.repository())
        );
    }
}
