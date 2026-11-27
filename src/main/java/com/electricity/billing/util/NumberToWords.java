package com.electricity.billing.util;

/**
 * Spells out rupee amounts in words using the Indian numbering system
 * (crore / lakh / thousand / hundred). Used for the "amount in words" line
 * on the bill receipt and the PDF.
 */
public final class NumberToWords {

    private static final String[] ONES = {
            "Zero", "One", "Two", "Three", "Four", "Five", "Six", "Seven",
            "Eight", "Nine", "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen",
            "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"
    };

    private static final String[] TENS = {
            "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    };

    private NumberToWords() {
    }

    /**
     * @param amount rupee amount, must be &ge; 0
     * @return e.g. {@code "Rupees One Thousand Two Hundred Only"}
     */
    public static String rupees(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount cannot be negative");
        }
        if (amount == 0) {
            return "Rupees Zero Only";
        }
        return "Rupees " + numberToWords(amount) + " Only";
    }

    private static String numberToWords(long amount) {
        if (amount < 20) {
            return ONES[(int) amount];
        }
        if (amount < 100) {
            int tens = (int) (amount / 10);
            int ones = (int) (amount % 10);
            return ones == 0 ? TENS[tens] : TENS[tens] + " " + ONES[ones];
        }
        if (amount < 1_000) {
            int hundreds = (int) (amount / 100);
            int rest = (int) (amount % 100);
            return rest == 0
                    ? ONES[hundreds] + " Hundred"
                    : ONES[hundreds] + " Hundred " + numberToWords(rest);
        }
        if (amount < 1_00_000) { // thousands
            long thousands = amount / 1_000;
            long rest = amount % 1_000;
            return rest == 0
                    ? numberToWords(thousands) + " Thousand"
                    : numberToWords(thousands) + " Thousand " + numberToWords(rest);
        }
        if (amount < 1_00_00_000) { // lakhs
            long lakhs = amount / 1_00_000;
            long rest = amount % 1_00_000;
            return rest == 0
                    ? numberToWords(lakhs) + " Lakh"
                    : numberToWords(lakhs) + " Lakh " + numberToWords(rest);
        }
        // crores (crore part can itself exceed 99, hence recursion)
        long crores = amount / 1_00_00_000;
        long rest = amount % 1_00_00_000;
        return rest == 0
                ? numberToWords(crores) + " Crore"
                : numberToWords(crores) + " Crore " + numberToWords(rest);
    }
}
