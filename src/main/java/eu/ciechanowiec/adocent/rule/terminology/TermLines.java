package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.document.line.TwoLineTitles;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.polish.DefinedTerms;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.rule.wording.Wording;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Term-comparison lines retain source addresses while omitting examples and explicitly defined names.
 *
 * @param parsed the document whose independent wording is compared
 */
record TermLines(ParsedDocument parsed) {

    private static final Pattern EXAMPLE_DELIMITER = Pattern.compile("^={4,}$");

    List<WordedLine> all() {
        DocumentSource source = this.parsed().document().source();
        Set<String> examples = examples(source.lines(), new TwoLineTitles(source).underlines());
        DefinedTerms defined = DefinedTerms.of(this.parsed());
        return new Wording(this.parsed()).lines().stream()
            .filter(line -> !examples.contains(place(line.masked())))
            .map(
                line -> new WordedLine(
                    new SourceLine(
                        line.masked().path(), line.masked().number(), defined.masked(line.wording())
                    )
                )
            ).toList();
    }

    /*
     * An example block displays sample text, and a sample is written in the terms of what it
     * illustrates rather than in the terms of the document around it, as when a bad example shows the
     * form a good example corrects. The run of equals signs under a title written on two lines
     * delimits nothing.
     */
    private static Set<String> examples(List<SourceLine> source, Set<Integer> underlines) {
        Set<String> inside = new HashSet<>();
        String open = "";
        for (int number = 1; number <= source.size(); number += 1) {
            open = underlines.contains(number) ? open : visited(source.get(number - 1), open, inside);
        }
        return inside;
    }

    private static String visited(SourceLine line, String open, Set<String> inside) {
        boolean delimits = EXAMPLE_DELIMITER.matcher(line.text()).matches();
        if (!delimits && !open.isEmpty()) {
            inside.add(place(line));
        }
        return delimits ? toggled(open, line.text()) : open;
    }

    private static String toggled(String open, String delimiter) {
        boolean closes = open.equals(delimiter);
        String opened = open.isEmpty() ? delimiter : open;
        return closes ? "" : opened;
    }

    static String place(SourceLine line) {
        return line.path() + ":" + line.number();
    }
}
