package com.electricity.billing.model;

/**
 * Read-only view of one tariff slab, used to render the tariff information card
 * on the dashboard. Not part of a bill; {@link SlabLine} carries billed amounts.
 *
 * @param range consumption range covered by the slab
 * @param rate  rate in rupees per unit
 */
public record TariffSlab(String range, double rate) {
}
