package eu.ciechanowiec.adocent.document.wording;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.parse.SourceRecord;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.facts.term.LegalField;
import eu.ciechanowiec.adocent.facts.term.LegalType;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;

/**
 * Original titles and native metadata that the authored-wording view protects.
 */
@UtilityClass
final class AuthoredEvidence {

    static Set<String> titles(Collection<BibliographyEntry> bibliography) {
        return bibliography.stream()
            .flatMap(
                entry -> Stream.concat(
                    Stream.of(entry.fields().getOrDefault(CommonField.TITLE, "")),
                    entry.type().filter(type -> type == LegalType.EU_RULING).stream()
                        .map(_ -> entry.fields().getOrDefault(LegalField.CASE_NAME, ""))
                )
            ).filter(title -> !title.isBlank()).collect(Collectors.toUnmodifiableSet());
    }

    static Set<Integer> exclusions(ParsedDocument parsed) {
        return parsed.wording().isPresent()
            ? new AuthorWording(
                parsed.document().source(), parsed.facts().sourceRecords(), parsed.document().markup().bibliography()
            ).excluded()
            : metadata(parsed.facts().sourceRecords());
    }

    static Set<Integer> metadata(Collection<SourceRecord> records) {
        return records.stream()
            .flatMap(
                sourceRecord -> Stream.concat(
                    Stream.of(sourceRecord.position()), sourceRecord.fields().stream()
                        .flatMap(fields -> fields.metadataLines().stream())
                )
            ).collect(Collectors.toUnmodifiableSet());
    }
}
