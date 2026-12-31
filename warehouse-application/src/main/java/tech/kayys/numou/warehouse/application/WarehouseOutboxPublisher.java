package tech.kayys.numou.warehouse.application;

/**
 * Transport adapter port. Implementations publish the immutable event envelope and must
 * preserve eventId as the downstream deduplication key.
 */
@FunctionalInterface
public interface WarehouseOutboxPublisher {
    void publish(WarehouseOutboxDispatchPort.ClaimedEvent event);
}
