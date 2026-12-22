package vn.phsms.billing.dto;

/** The highest amount a request about a whole Invoice may carry. */
final class AmountLimit {

    /**
     * In whole VND, the largest number the JavaScript of the web app holds exactly. No Invoice comes near it, though
     * one may exceed the highest single price.
     */
    static final long MAX_VND = 9_007_199_254_740_991L;

    private AmountLimit() {}
}
