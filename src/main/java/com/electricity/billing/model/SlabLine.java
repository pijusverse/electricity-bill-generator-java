package com.electricity.billing.model;

/**
 * One progressive-slab line item of a bill, e.g. "first 100 units at Rs 3.00".
 *
 * @param description human-readable slab description
 * @param units       units (kWh) billed inside this slab
 * @param rate        rate in rupees per unit for this slab
 * @param amount      charge for this slab ({@code units * rate})
 */
public record SlabLine(String description, int units, double rate, double amount) {
}
