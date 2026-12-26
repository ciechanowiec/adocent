package eu.ciechanowiec.adocent.output;

import eu.ciechanowiec.adocent.lint.LintContext;
import eu.ciechanowiec.adocent.lint.LintResult;
import eu.ciechanowiec.adocent.rule.readability.ProseMeasure;
import tools.jackson.core.JsonGenerator;

/**
 * One lint run written as one JSON object: what the run read and ran, and what it found.
 *
 * <p>The findings are the array {@link FindingsJson} writes, empty when the run found nothing.
 *
 * @param result what the run read, ran and found
 */
public record LintJson(LintResult result) {

    /**
     * Writes the run.
     *
     * @return the JSON object of the run
     */
    public String text() {
        return new JsonText(this::written).value();
    }

    private void written(JsonGenerator generator) {
        LintContext context = this.result().context();
        ProseMeasure prose = context.prose();
        generator.writeStartObject();
        generator.writeStringProperty("document", context.document());
        generator.writeStringProperty("language", context.language().label());
        generator.writeNumberProperty("rules", context.rules());
        generator.writeNumberProperty("words", prose.words());
        generator.writeNumberProperty("sentences", prose.sentences());
        generator.writeNumberProperty("pages", context.pages().count());
        generator.writeName("findings");
        new FindingsJson(this.result().findings()).written(generator);
        generator.writeEndObject();
    }
}
