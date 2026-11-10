package eu.ciechanowiec.adocent.rule.diagram.drawio;

/**
 * One proven source defect, before it is attached to each original image occurrence.
 *
 * @param rule   the structural rule name
 * @param page   page ID or one-based page index
 * @param detail the stable identifiers, predicate and repair, without diagram labels
 */
record DrawioIssue(String rule, String page, String detail) {

    String message(String asset) {
        return "Embedded draw.io source in %s, page %s: %s".formatted(asset, this.page(), this.detail());
    }
}
