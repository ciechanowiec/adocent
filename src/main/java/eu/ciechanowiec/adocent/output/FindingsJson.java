package eu.ciechanowiec.adocent.output;

import eu.ciechanowiec.adocent.lint.RaisedFinding;
import java.util.List;
import tools.jackson.core.JsonGenerator;

/**
 * The findings of one lint run written as one JSON array.
 *
 * <p>The array is the {@code findings} field of the answer of a lint run, and it is also written on
 * its own wherever the findings of a check are compared with what a fixture expects.
 *
 * <p>The array is empty when the run found nothing, which is what makes an empty result readable as
 * a result rather than as an absence of output. A finding names the file it was raised in rather
 * than the file the run was pointed at, so a finding inside an included file reads as belonging to
 * the file its author would open.
 *
 * @param findings the findings that survived suppression, in the order the output states them
 */
public record FindingsJson(List<RaisedFinding> findings) {

    /**
     * Copies the findings so that the output states the findings it was given.
     */
    public FindingsJson {
        findings = List.copyOf(findings);
    }

    @Override
    public List<RaisedFinding> findings() {
        return List.copyOf(this.findings);
    }

    /**
     * Writes the findings.
     *
     * @return the JSON array of findings, empty when the run found nothing
     */
    public String text() {
        return new JsonText(this::written).value();
    }

    /**
     * Writes the findings where a larger answer holds them.
     *
     * @param generator the generator of the answer, at the place the array belongs
     */
    void written(JsonGenerator generator) {
        generator.writeStartArray();
        this.findings().forEach(finding -> written(generator, finding));
        generator.writeEndArray();
    }

    private static void written(JsonGenerator generator, RaisedFinding finding) {
        generator.writeStartObject();
        generator.writeStringProperty("path", finding.path().toString());
        generator.writeStringProperty("rule", finding.rule().toString());
        generator.writeStringProperty("message", finding.message());
        generator.writeNumberProperty("line", finding.span().startLine());
        generator.writeNumberProperty("column", finding.span().startColumn());
        generator.writeStringProperty("severity", finding.severity().label());
        generator.writeEndObject();
    }
}
