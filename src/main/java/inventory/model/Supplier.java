package edu.bim2005.inventory.model;

import edu.bim2005.inventory.annotation.NotBlank;

/**
 * Represents a clothing supplier (e.g., textile manufacturer or wholesaler).
 * Implemented as a Java record for immutability and automatic equals/hashCode.
 */
public record Supplier(
        long id,
        @NotBlank(message = "Supplier name is required")
        String name,
        @NotBlank(message = "Contact email is required")
        String contactEmail,
        @NotBlank(message = "Phone number is required")
        String phone,
        @NotBlank(message = "City is required")
        String city
) {
    public Supplier withId(long newId) {
        return new Supplier(newId, name, contactEmail, phone, city);
    }
}
