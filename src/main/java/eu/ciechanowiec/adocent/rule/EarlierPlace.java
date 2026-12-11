package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.CommonMessage;
import eu.ciechanowiec.adocent.wording.WordingCatalog;

/**
 * Where an earlier occurrence stands, said from the place of a later one.
 *
 * <p>The file is named only when the earlier occurrence stands in another file than the later one,
 * because a finding already names the file it is raised in.
 *
 * @param first the earlier occurrence
 * @param here  the later occurrence the finding is raised at
 */
public record EarlierPlace(SourceSpan first, SourceSpan here) {

    /**
     * Says where the earlier occurrence stands.
     *
     * @param language the language of the checked text
     * @return the line of the earlier occurrence, and its file when that is another file
     */
    public String said(Language language) {
        WordingCatalog wording = WordingCatalog.carried();
        int line = this.first().startLine();
        return this.first().path().equals(this.here().path())
            ? wording.formatted(CommonMessage.AT_LINE, language, line)
            : wording.formatted(CommonMessage.AT_FILE_LINE, language, line, this.first().path());
    }
}
