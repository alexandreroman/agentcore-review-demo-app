package com.example.orders;

/**
 * Projection of an order line: only what {@link OrderSummary} needs, without hydrating the entity.
 */
interface OrderLineSummary extends PricedLine {

    Long getOrderId();
}
