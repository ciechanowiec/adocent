package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The lines of author wording the term check reads, each beside the line its author wrote.
 *
 * <p>Whether the markup of a line dictates the case of its words is read from the line as its author
 * wrote it, before the uses of defined names are blanked out of it. A heading and a block title are
 * written in the case their markup gives them, and so is the first row of a table, which is its
 * heading row often enough that its case is not read as a choice.
 *
 * @param lines   the lines of author wording, in the order the document writes them
 * @param written the text of each source line, by the place it is written at
 */
record TermSource(List<WordedLine> lines, Map<String, String> written) {

    private static final Pattern DICTATED = Pattern.compile("^(?:=+\\s|\\.[^\\s.]).*");

    private static final String TABLE = "|===";

    private static final String CELL = "|";

    /*
     * A Polish name the dictionary doesn't know is inflected by an ending written straight after it,
     * as in "SiteGroundu". These are the endings such a form adds to the name.
     */
    private static final Set<String> ENDINGS = Set.of("u", "a", "em", "ie", "owi", "ów", "y", "ach", "ami", "om");

    TermSource {
        lines = List.copyOf(lines);
        written = Map.copyOf(written);
    }

    @Override
    public List<WordedLine> lines() {
        return List.copyOf(this.lines);
    }

    @Override
    public Map<String, String> written() {
        return Map.copyOf(this.written);
    }

    /**
     * Reads the lines of a document.
     *
     * @param parsed the document
     * @return its lines of author wording beside the lines as written
     */
    static TermSource of(ParsedDocument parsed) {
        Map<String, String> written = parsed.document().source().lines().stream()
            .collect(Collectors.toMap(TermLines::place, SourceLine::text, (first, _) -> first));
        return new TermSource(new TermLines(parsed).all(), written);
    }

    /**
     * Reads one line with the given wording.
     *
     * @param index   the position of the line among the lines
     * @param wording the wording the line is read with
     * @return the line, knowing where its markup dictates the case of a word
     */
    TermLine line(int index, String wording) {
        List<WordedLine> read = this.lines();
        String place = TermLines.place(read.get(index).masked());
        return new TermLine(wording, this.written().getOrDefault(place, ""), dictated(read, index));
    }

    /**
     * Gives the runs of words every line writes in the wording left to it.
     *
     * <p>A capitalized Polish word the dictionary doesn't know is compared as the shorter such word
     * whose inflection it is, so a name and its inflected forms are one term.
     *
     * @param reading  the reading of words in the document's language
     * @param owned    the wording left to each line once the uses of defined names are blanked
     * @param language the language of the document
     * @return the runs, in the order the document writes them
     */
    List<TermRun> runs(TermReading reading, List<String> owned, Language language) {
        List<WordedLine> read = this.lines();
        List<TermRun> runs = IntStream.range(0, read.size()).boxed().flatMap(
            index -> {
                SourceLine line = withText(read.get(index).masked(), owned.get(index));
                return this.line(index, owned.get(index)).runs(reading).stream()
                    .map(words -> new TermRun(line, words));
            }
        ).toList();
        return language == Language.POLISH ? based(runs) : runs;
    }

    /**
     * Gives the lines whose words are read as single words, which leaves out headings and block
     * titles.
     *
     * @param owned the wording left to each line once the uses of defined names are blanked
     * @return the lines, each holding the wording left to it
     */
    List<SourceLine> worded(List<String> owned) {
        List<WordedLine> read = this.lines();
        return IntStream.range(0, read.size())
            .filter(index -> !DICTATED.matcher(read.get(index).wording().strip()).matches())
            .mapToObj(index -> withText(read.get(index).masked(), owned.get(index)))
            .toList();
    }

    private static SourceLine withText(SourceLine line, String text) {
        return new SourceLine(line.path(), line.number(), text);
    }

    private static boolean dictated(List<WordedLine> lines, int index) {
        String wording = lines.get(index).wording().strip();
        boolean heading = DICTATED.matcher(wording).matches();
        boolean cell = wording.startsWith(CELL) && !wording.startsWith(TABLE);
        boolean header = cell && opensTable(lines, index);
        return heading || header;
    }

    private static boolean opensTable(List<WordedLine> lines, int index) {
        long delimiters = lines.subList(0, index).stream().filter(TermSource::delimits).count();
        return index > 0 && delimits(lines.get(index - 1)) && delimiters % 2 == 1;
    }

    private static boolean delimits(WordedLine line) {
        return line.wording().strip().startsWith(TABLE);
    }

    private static List<TermRun> based(List<TermRun> runs) {
        Set<String> unknown = runs.stream()
            .flatMap(run -> run.words().stream())
            .filter(word -> !word.known() && word.capitalized())
            .map(TermWord::lemma)
            .collect(Collectors.toSet());
        Map<String, String> bases = unknown.stream()
            .flatMap(form -> unknown.stream().filter(base -> inflects(form, base)).map(base -> Map.entry(form, base)))
            .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (first, _) -> first));
        return runs.stream().map(run -> run.comparedAs(bases)).toList();
    }

    private static boolean inflects(String form, String base) {
        boolean longer = form.length() > base.length() && form.startsWith(base);
        return longer && ENDINGS.contains(form.substring(base.length()));
    }
}
