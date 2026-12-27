package com.expensemanager.domain;

import java.util.Map;
import java.util.Optional;

/**
 * Maps standard 4-digit ISO 18245 / NPCI UPI Merchant Category Codes (mc=) to ExpenseManager categories.
 * Returns Optional.empty() for personal P2P QRs (mc=0000) or unmapped codes so keyword/fallback rules apply.
 */
public final class MccMapper {

    private static final Map<String, PaymentCategory> MCC_TO_CATEGORY = Map.ofEntries(
            // Outside Food: Restaurants, Fast Food, Bakeries, Caterers
            Map.entry("5812", PaymentCategory.OUTSIDE_FOOD),
            Map.entry("5814", PaymentCategory.OUTSIDE_FOOD),
            Map.entry("5462", PaymentCategory.OUTSIDE_FOOD),
            Map.entry("5811", PaymentCategory.OUTSIDE_FOOD),

            // Grocery: Supermarkets, Dairy, Meat/Produce, Kirana / Misc Food Stores
            Map.entry("5411", PaymentCategory.GROCERY),
            Map.entry("5422", PaymentCategory.GROCERY),
            Map.entry("5441", PaymentCategory.GROCERY),
            Map.entry("5451", PaymentCategory.GROCERY),
            Map.entry("5499", PaymentCategory.GROCERY),

            // Paan Shop: Cigar / Tobacco / Paan Stores
            Map.entry("5993", PaymentCategory.PAAN_SHOP),

            // Liquor: Package Stores (Beer, Wine, Liquor) & Bars/Pubs/Taverns
            Map.entry("5921", PaymentCategory.LIQUOR),
            Map.entry("5813", PaymentCategory.LIQUOR),

            // Lifestyle: Dept Stores, Apparel, Footwear, Electronics, Cosmetics, Jewelry, Salon/Gym
            Map.entry("5311", PaymentCategory.LIFESTYLE),
            Map.entry("5611", PaymentCategory.LIFESTYLE),
            Map.entry("5621", PaymentCategory.LIFESTYLE),
            Map.entry("5631", PaymentCategory.LIFESTYLE),
            Map.entry("5651", PaymentCategory.LIFESTYLE),
            Map.entry("5655", PaymentCategory.LIFESTYLE),
            Map.entry("5661", PaymentCategory.LIFESTYLE),
            Map.entry("5691", PaymentCategory.LIFESTYLE),
            Map.entry("5712", PaymentCategory.LIFESTYLE),
            Map.entry("5732", PaymentCategory.LIFESTYLE),
            Map.entry("5941", PaymentCategory.LIFESTYLE),
            Map.entry("5944", PaymentCategory.LIFESTYLE),
            Map.entry("5977", PaymentCategory.LIFESTYLE),
            Map.entry("7230", PaymentCategory.LIFESTYLE),
            Map.entry("7298", PaymentCategory.LIFESTYLE),
            Map.entry("7997", PaymentCategory.LIFESTYLE),

            // Entertainment: Cable/OTT/Streaming, Digital Goods, Movies/Cinemas, Events
            Map.entry("4899", PaymentCategory.ENTERTAINMENT),
            Map.entry("5815", PaymentCategory.ENTERTAINMENT),
            Map.entry("5816", PaymentCategory.ENTERTAINMENT),
            Map.entry("5817", PaymentCategory.ENTERTAINMENT),
            Map.entry("5818", PaymentCategory.ENTERTAINMENT),
            Map.entry("7832", PaymentCategory.ENTERTAINMENT),
            Map.entry("7922", PaymentCategory.ENTERTAINMENT),
            Map.entry("7929", PaymentCategory.ENTERTAINMENT),
            Map.entry("7991", PaymentCategory.ENTERTAINMENT),
            Map.entry("7996", PaymentCategory.ENTERTAINMENT)
    );

    private MccMapper() {
    }

    public static Optional<PaymentCategory> fromMcc(String rawMcc) {
        if (rawMcc == null) return Optional.empty();
        String code = rawMcc.trim();
        if (code.isEmpty() || "0000".equals(code)) {
            return Optional.empty();
        }
        return Optional.ofNullable(MCC_TO_CATEGORY.get(code));
    }
}
