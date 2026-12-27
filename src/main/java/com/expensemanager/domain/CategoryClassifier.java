package com.expensemanager.domain;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Pure, stateless, priority-ordered payment categorizer.
 *
 * Priority order prevents brand collisions:
 *  1. Multi-word disambiguation & OTT/Entertainment (Swiggy Instamart -> GROCERY, Amazon Prime / AutoPay -> ENTERTAINMENT)
 *  2. Grocery brands & keywords (Blinkit, Zepto, BigBasket, DMart, kirana...)
 *  3. Paan shop keywords (paan, pan shop, pan bhandar, betel...)
 *  4. Liquor keywords & stores (wine, liquor, theka, beer, whisky, living liquidz...)
 *  5. Outside food & restaurants (Swiggy, Zomato, cafes, restaurants, biryani...)
 *  6. Lifestyle & shopping (Amazon, Flipkart, Myntra, Ajio, Nykaa...)
 *  7. Default fallback (person names like "MANU BHATIA" & unknown -> MISCELLANEOUS)
 */
public final class CategoryClassifier {

    private static final Set<String> GENERIC_MERCHANTS = Set.of(
            "", "payment", "bank debit", "upi", "upi payment", "merchant", "unknown"
    );

    private static final Pattern AUTOPAY_SIGNAL = Pattern.compile(
            "\\b(?:autopay|auto-pay|auto\\s+pay|auto-debited|auto\\s+debit|e-?mandate|mandate|standing\\s+instruction|subscription|recurring)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private static final List<String> INSTAMART_GROCERY_SIGNALS = List.of(
            "swiggy instamart", "instamart"
    );

    private static final List<String> ENTERTAINMENT_SIGNALS = List.of(
            "jiohotstar", "jio hotstar", "hotstar", "netflix", "amazon prime", "prime video",
            "primevideo", "spotify", "youtube premium", "yt music", "youtube music", "sonyliv",
            "sony liv", "zee5", "jiocinema", "jio cinema", "disney+", "disney plus", "apple tv",
            "apple music", "bookmyshow", "pvr", "inox", "cinepolis", "audible", "crunchyroll",
            "playstation", "xbox", "steam", "cinema", "movie", "multiplex", "ott"
    );

    private static final List<String> GROCERY_SIGNALS = List.of(
            "blinkit", "blink it", "zepto", "bigbasket", "big basket", "bbnow", "bb daily",
            "dmart", "d-mart", "reliance fresh", "reliance smart", "jiomart", "jio mart",
            "more supermarket", "spencers", "nature's basket", "country delight", "milkbasket",
            "mother dairy", "supermarket", "hypermarket", "grocery", "groceries", "grocer",
            "kirana", "sabzi", "vegetable", "vegetables", "fruits", "dairy", "provision store"
    );

    private static final List<String> PAAN_SHOP_SIGNALS = List.of(
            "paan", "pan shop", "pan bhandar", "pan bhan", "pan palace", "pan corner",
            "pan centre", "pan center", "pan stall", "pan house", "pan dukan", "panwadi",
            "paanwadi", "betel", "tambaku", "tobacco", "smoke shop", "cigarette", "hookah"
    );

    // Matches standalone word "pan" (e.g. "Mithla Pan Bhan", "Gupta Pan") while avoiding
    // names like "Pankaj", "Pantaloons", "Company", or government "PAN Card" fees.
    private static final Pattern STANDALONE_PAN = Pattern.compile(
            "(?<![a-z0-9])pan(?![a-z0-9])(?!\\s+card\\b)",
            Pattern.CASE_INSENSITIVE
    );

    private static final List<String> LIQUOR_SIGNALS = List.of(
            "liquor", "wine shop", "wines", "wine", "theka", "beer", "whisky", "whiskey",
            "vodka", "rum", "spirits", "brewery", "brewpub", "madhuloka", "living liquidz",
            "tonique", "hipbar", "alcohol", "distillery", "tasmac", "bevco", "ksbcl", "msil",
            "bar and restaurant", "bar &", "lounge bar", "pub"
    );

    private static final List<String> OUTSIDE_FOOD_SIGNALS = List.of(
            "swiggy", "zomato", "eatsure", "eatclub", "magicpin", "dominos", "domino's",
            "pizza hut", "mcdonald", "kfc", "burger king", "subway", "starbucks",
            "cafe coffee day", "ccd", "third wave", "blue tokai", "chaayos", "chai point",
            "haldiram", "bikanervala", "barbeque nation", "behrouz", "faasos", "oven story",
            "wow momo", "dunkin", "baskin", "naturals ice", "restaurant", "restaurent",
            "cafe", "coffee", "bakery", "bakers", "biryani", "dhaba", "kitchen", "bistro",
            "diner", "canteen", "tiffin", "sweets", "mithai", "snacks", "food", "pizza",
            "burger", "shawarma", "momos", "chaat", "dosa", "idli", "chai", "tea stall",
            "hotel", "eatery", "dining", "grill", "tandoor"
    );

    private static final List<String> LIFESTYLE_SIGNALS = List.of(
            "amazon", "amzn", "flipkart", "myntra", "ajio", "nykaa", "meesho", "tata cliq",
            "tatacliq", "snapdeal", "shoppers stop", "westside", "zudio", "zara", "h&m",
            "uniqlo", "decathlon", "nike", "adidas", "puma", "croma", "reliance digital",
            "vijay sales", "apple store", "ikea", "urban ladder", "pepperfry", "lenskart",
            "titan", "tanishq", "firstcry", "lifestyle", "pantaloons", "max fashion",
            "salon", "spa", "gym", "cult.fit", "cultfit", "clothing", "apparel", "fashion",
            "footwear", "shoes", "electronics", "boutique", "cosmetics"
    );

    private CategoryClassifier() {
    }

    public static String normalizeMerchant(String merchant) {
        if (merchant == null) return "";
        return merchant.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    public static boolean isLearnableMerchant(String merchant) {
        String norm = normalizeMerchant(merchant);
        return norm.length() >= 2 && !GENERIC_MERCHANTS.contains(norm);
    }

    public static PaymentCategory classify(String merchant, String note, boolean autoPayFlag) {
        String combined = (normalizeMerchant(merchant) + " " + normalizeMerchant(note)).trim();
        boolean isAutoPay = autoPayFlag || AUTOPAY_SIGNAL.matcher(combined).find();

        if (combined.isEmpty()) {
            return isAutoPay ? PaymentCategory.ENTERTAINMENT : PaymentCategory.MISCELLANEOUS;
        }

        // 1. Disambiguate multi-word brands first
        if (containsAny(combined, INSTAMART_GROCERY_SIGNALS)) {
            return PaymentCategory.GROCERY;
        }
        if (containsAny(combined, ENTERTAINMENT_SIGNALS)) {
            return PaymentCategory.ENTERTAINMENT;
        }

        // 2. Specific vertical categories
        if (containsAny(combined, GROCERY_SIGNALS)) {
            return PaymentCategory.GROCERY;
        }
        if (containsAny(combined, PAAN_SHOP_SIGNALS) || STANDALONE_PAN.matcher(combined).find()) {
            return PaymentCategory.PAAN_SHOP;
        }
        if (containsAny(combined, LIQUOR_SIGNALS)) {
            return PaymentCategory.LIQUOR;
        }
        if (containsAny(combined, OUTSIDE_FOOD_SIGNALS)) {
            return PaymentCategory.OUTSIDE_FOOD;
        }
        if (containsAny(combined, LIFESTYLE_SIGNALS)) {
            return PaymentCategory.LIFESTYLE;
        }

        // 3. Generic app AutoPay / subscription mandate defaults to Entertainment
        if (isAutoPay) {
            return PaymentCategory.ENTERTAINMENT;
        }

        // 4. Person-to-person transfers (e.g. "MANU BHATIA") & unrecognized merchants
        return PaymentCategory.MISCELLANEOUS;
    }

    private static boolean containsAny(String text, List<String> keywords) {
        for (String kw : keywords) {
            if (matchesKeyword(text, kw)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesKeyword(String text, String keyword) {
        // Short words (<= 4 chars like "rum", "gin", "pub", "bar", "ccd", "kfc", "pvr", "spa", "gym", "ott", "tea")
        // require word boundaries so "kumar" doesn't match "rum" or "republic" doesn't match "pub"!
        if (keyword.length() <= 4 && keyword.chars().allMatch(Character::isLetterOrDigit)) {
            Pattern p = Pattern.compile("(?<![a-z0-9])" + Pattern.quote(keyword) + "(?![a-z0-9])");
            return p.matcher(text).find();
        }
        return text.contains(keyword);
    }
}
