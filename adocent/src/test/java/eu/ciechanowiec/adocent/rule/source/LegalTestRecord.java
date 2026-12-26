package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.facts.term.LegalValue;
import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.util.stream.Collectors;

/**
 * The same source-record scenario written with each language's prescribed labels and values.
 *
 * @param root     the isolated document directory
 * @param language the scenario language
 */
record LegalTestRecord(Path root, Language language) {

    private static final String WORDING_PREFIX = "@";

    private static final String SEPARATOR = ":: ";

    SourceReading reading(String fields) {
        String localized = fields.lines().map(this::line).collect(Collectors.joining("\n"));
        return new SourceWorkspace(this.root(), this.language()).reading(
            "= Evidence\n\n[[sources]]\n== " + WordingCatalog.carried().text(
                MarkerWording.SOURCES, this.language()
            ) + "\n\n. [[record,Record]]_Record_\n[horizontal.source-fields]\n"
                + this.line("Title:: Record") + "\n" + localized + "\n" + this.line("Not archived:: Paper copy") + "\n"
        );
    }

    private String line(String line) {
        int boundary = line.indexOf(SEPARATOR);
        SourceFieldName key = WordingCatalog.carried().field(line.substring(0, boundary)).orElseThrow();
        String value = line.substring(boundary + SEPARATOR.length());
        return WordingCatalog.carried().text(key, this.language()) + SEPARATOR + this.value(key, value);
    }

    private String value(SourceFieldName key, String value) {
        if (value.startsWith(WORDING_PREFIX)) {
            return WordingCatalog.carried().text(new LegalValue(value.substring(1)), this.language());
        }
        return key == CommonField.TYPE
            ? WordingCatalog.carried().text(WordingCatalog.carried().type(value).orElseThrow(), this.language())
            : value;
    }
}
