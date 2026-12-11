package com.pricescout.dao;

/**
 * A product's category comes from which ISA subclass table it appears in.
 * SUBCLASS_UNION is a UNION of three SELECTs, one per subclass, each tagging its rows with the category name.
 * LEFT JOIN it to products: a product in none of the three gets NULL, which label() turns into "Other".
 */
final class Categories {

    static final String SUBCLASS_UNION =
        "(SELECT product_id, 'Electronics' AS category FROM electronics " +
        " UNION SELECT product_id, 'Household' AS category FROM household " +
        " UNION SELECT product_id, 'Books' AS category FROM books)";

    /** Join this after "products p" to get a cat.category column. */
    static final String JOIN = " LEFT JOIN " + SUBCLASS_UNION + " cat ON cat.product_id = p.product_id ";

    static final String OTHER = "Other";

    private Categories() { }

    /** NULL from the LEFT JOIN means the product has no subclass row. */
    static String label(String category) {
        return category == null ? OTHER : category;
    }
}
