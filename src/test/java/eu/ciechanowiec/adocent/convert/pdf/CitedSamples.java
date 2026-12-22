package eu.ciechanowiec.adocent.convert.pdf;

/*
 * Synthetic documents that cite much: one of blocks marking footnotes and one of source records. Their
 * wording is drawn the way the other layout samples draw theirs.
 */
record CitedSamples(LayoutSamples samples) {

    private static final int NOTED = 140;

    private static final int RECORDS = 130;

    private static final int PART = 18;

    /*
     * Paragraphs and list items that mark one or two footnotes each, every third of which marks a named note
     * of the block before it again.
     */
    String notes() {
        return LayoutSamples.headed("Notes", NOTED, index -> this.opening(index) + this.noted(index));
    }

    /*
     * The records of a long list of sources, whose fields the theme sets small and close together.
     */
    String records() {
        return "= Records\n\n== Sources\n\n" + LayoutSamples.headed("", RECORDS, this::sourceRecord).substring(4);
    }

    private String opening(int index) {
        return (index % PART == 0 ? "== Part %d%n%n".formatted(index) : "") + (index % 2 == 0 ? "" : ". ");
    }

    private String noted(int index) {
        String again = index % 3 == 2 ? "footnote:note-%d[]".formatted(index - 1) : "";
        return "%sfootnote:note-%d[%s] %sfootnote:[%s] %s%s".formatted(
            this.sentence(6, 28), index, this.sentence(8, 45), this.sentence(6, 28), this.sentence(4, 20),
            this.sentence(6, 28), again
        );
    }

    private String sourceRecord(int index) {
        return """
            . [[record-%1$d,Record %1$d]]_Record %1$d_
            [horizontal.source-fields]
            Title:: %2$s
            Type:: Report
            Status:: final
            Description:: %3$s
            Archived as:: `.adocent/resources/sources/reports/record-%1$d.txt`
            SHA-256:: `+%4$s+`""".formatted(index, this.sentence(4, 12), this.sentence(10, 40), "0a1b".repeat(16));
    }

    private String sentence(int fewest, int most) {
        return this.samples().sentence(fewest, most);
    }
}
