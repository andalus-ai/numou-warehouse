package tech.kayys.numou.warehouse.application;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Lease-based port for claiming and acknowledging durable outbox records. */
public interface WarehouseOutboxDispatchPort {
    List<ClaimedEvent> claim(String workerId, int limit, Duration lease);
    void markPublished(String eventId, String workerId);
    void releaseForRetry(String eventId, String workerId, String error);

    record ClaimedEvent(String eventId, String tenantId, String aggregateId, long aggregateVersion,
                        String eventType, String payload, Instant occurredAt, int deliveryAttempts,
                        String claimOwner, Instant claimUntil) { }
}
