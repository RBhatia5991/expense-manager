package com.expensemanager.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CategoryClassifierTest {

    @Test
    void classifiesAllSevenCategoriesAndDisambiguatesBrands() {
        // Outside Food
        assertThat(CategoryClassifier.classify("Swiggy", null, false)).isEqualTo(PaymentCategory.OUTSIDE_FOOD);
        assertThat(CategoryClassifier.classify("Zomato", null, false)).isEqualTo(PaymentCategory.OUTSIDE_FOOD);
        assertThat(CategoryClassifier.classify("Paradise Biryani Restaurant", null, false)).isEqualTo(PaymentCategory.OUTSIDE_FOOD);

        // Grocery (including Swiggy Instamart disambiguation!)
        assertThat(CategoryClassifier.classify("Blinkit", null, false)).isEqualTo(PaymentCategory.GROCERY);
        assertThat(CategoryClassifier.classify("Zepto", null, false)).isEqualTo(PaymentCategory.GROCERY);
        assertThat(CategoryClassifier.classify("Swiggy Instamart", null, false)).isEqualTo(PaymentCategory.GROCERY);

        // Paan Shop (including bank-truncated UPI names like "Mithla Pan Bhan")
        assertThat(CategoryClassifier.classify("Gupta Paan Shop", null, false)).isEqualTo(PaymentCategory.PAAN_SHOP);
        assertThat(CategoryClassifier.classify("Shree Ram Pan Bhandar", null, false)).isEqualTo(PaymentCategory.PAAN_SHOP);
        assertThat(CategoryClassifier.classify("Mithla Pan Bhan", null, false)).isEqualTo(PaymentCategory.PAAN_SHOP);

        // Liquor
        assertThat(CategoryClassifier.classify("Living Liquidz Wine Shop", null, false)).isEqualTo(PaymentCategory.LIQUOR);
        assertThat(CategoryClassifier.classify("City Liquor Mart", null, false)).isEqualTo(PaymentCategory.LIQUOR);

        // Lifestyle
        assertThat(CategoryClassifier.classify("Amazon Pay India", null, false)).isEqualTo(PaymentCategory.LIFESTYLE);
        assertThat(CategoryClassifier.classify("Flipkart Internet", null, false)).isEqualTo(PaymentCategory.LIFESTYLE);

        // Entertainment (including Amazon Prime & AutoPay disambiguation!)
        assertThat(CategoryClassifier.classify("JioHotstar", "AutoPay mandate", true)).isEqualTo(PaymentCategory.ENTERTAINMENT);
        assertThat(CategoryClassifier.classify("Netflix", null, true)).isEqualTo(PaymentCategory.ENTERTAINMENT);
        assertThat(CategoryClassifier.classify("Amazon Prime", null, true)).isEqualTo(PaymentCategory.ENTERTAINMENT);
        assertThat(CategoryClassifier.classify("Some OTT App", "UPI AutoPay mandate", true)).isEqualTo(PaymentCategory.ENTERTAINMENT);

        // Miscellaneous (person-to-person, and no false match on "rum" in "KUMAR" or "pan" in "Pankaj"!)
        assertThat(CategoryClassifier.classify("MANU BHATIA", null, false)).isEqualTo(PaymentCategory.MISCELLANEOUS);
        assertThat(CategoryClassifier.classify("ARUN KUMAR", null, false)).isEqualTo(PaymentCategory.MISCELLANEOUS);
        assertThat(CategoryClassifier.classify("Pankaj Sharma", null, false)).isEqualTo(PaymentCategory.MISCELLANEOUS);
    }

    @Test
    void mapsOfficialUpiMerchantCategoryCodesAccurately() {
        assertThat(MccMapper.fromMcc("5812")).contains(PaymentCategory.OUTSIDE_FOOD);
        assertThat(MccMapper.fromMcc("5411")).contains(PaymentCategory.GROCERY);
        assertThat(MccMapper.fromMcc("5993")).contains(PaymentCategory.PAAN_SHOP);
        assertThat(MccMapper.fromMcc("5921")).contains(PaymentCategory.LIQUOR);
        assertThat(MccMapper.fromMcc("5691")).contains(PaymentCategory.LIFESTYLE);
        assertThat(MccMapper.fromMcc("7832")).contains(PaymentCategory.ENTERTAINMENT);
        assertThat(MccMapper.fromMcc("0000")).isEmpty();
        assertThat(MccMapper.fromMcc(null)).isEmpty();
    }
}
