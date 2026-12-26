package eu.ciechanowiec.adocent.worker;

import java.util.List;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * One run of lines of a source file that differs from the last commit, as Git counts a hunk.
 *
 * <p>A run that adds or changes lines names the first of them and how many there are. A run that only
 * deletes lines occupies no line now, so it names the line it follows and a count of zero. The lines
 * themselves are kept up to a limit, for a reader to see what the run was and is, while the counts
 * stay whole.
 *
 * @param path    the file, relative to the project repository root
 * @param line    the first line of the run now, or the line a deletion follows, which is zero at the top
 * @param count   how many lines the run holds now
 * @param removed how many lines the run held at the last commit
 * @param was     the lines the run held at the last commit, up to the limit
 * @param now     the lines the run holds now, up to the limit
 */
record SourceChange(String path, int line, int count, int removed, List<String> was, List<String> now) {

    /**
     * The most lines of each side a change keeps, so one large change can't swamp what a preview is sent.
     */
    static final int KEPT = 40;

    /**
     * Copies the lines so that the change states what it was given, and keeps no more than the limit.
     */
    SourceChange {
        was = was.stream().limit(KEPT).toList();
        now = now.stream().limit(KEPT).toList();
    }

    @Override
    public List<String> was() {
        return List.copyOf(this.was);
    }

    @Override
    public List<String> now() {
        return List.copyOf(this.now);
    }

    void written(ArrayNode into) {
        ObjectNode change = into.addObject();
        change.put("path", this.path());
        change.put("line", this.line());
        change.put("count", this.count());
        change.put("removed", this.removed());
        this.was().forEach(change.putArray("was")::add);
        this.now().forEach(change.putArray("now")::add);
    }
}
