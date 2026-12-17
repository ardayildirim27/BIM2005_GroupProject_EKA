package inventory.model;

public enum MovementType {
    PURCHASE(1),  // goods received from a supplier
    SALE(-1),     // sold to a customer
    RETURN(1);    // returned by a customer

    private final int sign;

    MovementType(int sign) {
        this.sign = sign;
    }

    /** +1 adds to stock, -1 removes from stock. */
    public int sign() {
        return sign;
    }
}
