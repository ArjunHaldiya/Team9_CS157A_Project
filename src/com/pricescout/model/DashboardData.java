package com.pricescout.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything the admin analytics dashboard shows. Filled by AdminDashboardDAO using SELECTs only. */
public class DashboardData {

    /** Headline numbers, in display order (label -> value). */
    public final Map<String, Long> kpis = new LinkedHashMap<>();
    public final List<CategoryRow> categories = new ArrayList<>();
    public final List<StoreRow> stores = new ArrayList<>();
    public final List<ProductRow> mostWatched = new ArrayList<>();
    public final List<ProductRow> mostCarted = new ArrayList<>();
    public long productsCompared;      // products listed at 2+ stores (where a "lowest price" means something)

    public static class CategoryRow {
        public final String name; public final long products; public final long listings; public final BigDecimal avgPrice;
        public CategoryRow(String name, long products, long listings, BigDecimal avgPrice) {
            this.name = name; this.products = products; this.listings = listings; this.avgPrice = avgPrice;
        }
    }

    public static class StoreRow {
        public final String name; public final long listings; public final long lowestWins; public final BigDecimal avgPrice;
        public StoreRow(String name, long listings, long lowestWins, BigDecimal avgPrice) {
            this.name = name; this.listings = listings; this.lowestWins = lowestWins; this.avgPrice = avgPrice;
        }
    }

    public static class ProductRow {
        public final int productId; public final String name; public final long count; public final long extra;
        public ProductRow(int productId, String name, long count, long extra) {
            this.productId = productId; this.name = name; this.count = count; this.extra = extra;
        }
    }
}
