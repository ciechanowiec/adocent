package eu.ciechanowiec.adocent.api;

/**
 * One native list member and the body attached to its opening.
 *
 * @param item     the existing item model
 * @param position the one-based expanded source position
 * @param attached whether the native item has child blocks
 */
public record ListMember(ListItem item, int position, boolean attached) {
}
