package vn.phsms.shared;

/** The highest price anyone may enter for one Service or one unit of a Medicine. */
public final class PriceLimit {

    /**
     * In whole VND, far above any real price. An Invoice adds up prices times quantities, so the bound keeps its total
     * within what a {@code long}, and a number in the JavaScript of the web app, holds exactly.
     */
    public static final long MAX_VND = 1_000_000_000;

    private PriceLimit() {}
}
