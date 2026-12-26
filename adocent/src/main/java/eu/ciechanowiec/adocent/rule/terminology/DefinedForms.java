package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.markup.anchor.AnchoredName;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The uses of the names a document defines at an anchor, with the form each name takes.
 *
 * <p>A defined name is compared with its definition alone, so its uses are blanked out of the wording
 * that other terms and single words are compared in, the way a capitalized Polish short name is.
 *
 * @param uses  every use of a defined name, in the order the document writes them
 * @param forms the form each defined name takes
 */
record DefinedForms(List<DefinedUse> uses, Map<AnchoredName, String> forms) {

    DefinedForms {
        uses = List.copyOf(uses);
        forms = Map.copyOf(forms);
    }

    @Override
    public List<DefinedUse> uses() {
        return List.copyOf(this.uses);
    }

    @Override
    public Map<AnchoredName, String> forms() {
        return Map.copyOf(this.forms);
    }

    /**
     * Finds the uses of the names a document defines.
     *
     * @param parsed     the document
     * @param vocabulary the project's exact declared names
     * @param source     the lines of the document
     * @param reading    the reading of words in the document's language
     * @return the uses with the form of each name
     */
    static DefinedForms of(ParsedDocument parsed, Vocabulary vocabulary, TermSource source, TermReading reading) {
        DefinedNames defined = DefinedNames.of(AnchoredName.of(parsed, vocabulary), reading);
        List<WordedLine> lines = source.lines();
        List<DefinedUse> uses = IntStream.range(0, lines.size()).boxed().flatMap(
            index -> {
                WordedLine line = lines.get(index);
                return defined.uses(line.masked(), source.line(index, line.wording()).cut(reading)).stream();
            }
        ).toList();
        return new DefinedForms(uses, defined.forms(uses));
    }

    /**
     * Reports every use written otherwise than the form of its name.
     *
     * @param language the language of the document
     * @return the findings, in the order the uses are written
     */
    List<Finding> findings(Language language) {
        Map<AnchoredName, String> chosen = this.forms();
        return this.uses().stream()
            .flatMap(use -> departure(use, chosen.getOrDefault(use.name(), use.name().name()), language).stream())
            .toList();
    }

    /**
     * Blanks the uses out of the wording of every line.
     *
     * @param lines the lines of the document
     * @return the wording of each line with the uses on it blanked
     */
    List<String> owned(List<WordedLine> lines) {
        Map<String, List<DefinedUse>> placed = this.uses().stream()
            .collect(Collectors.groupingBy(use -> TermLines.place(use.line())));
        return lines.stream().map(
            line -> placed.getOrDefault(TermLines.place(line.masked()), List.of()).stream()
                .reduce(line.wording(), (text, use) -> use.blanked(text), (first, _) -> first)
        ).toList();
    }

    private static Optional<Finding> departure(DefinedUse use, String form, Language language) {
        return Optional.of(use).filter(departing -> departing.departs(form))
            .map(departing -> departing.found(TermForm.variant(language, departing.written(), form)));
    }
}
