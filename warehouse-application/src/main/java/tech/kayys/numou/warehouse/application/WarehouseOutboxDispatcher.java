package tech.kayys.numou.warehouse.application;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * At-least-once outbox dispatcher. A crash after transport acceptance but before marking
 * published can redeliver; downstream consumers must deduplicate by eventId.
 */
public final class WarehouseOutboxDispatcher {
    private final WarehouseOutboxDispatchPort outbox;
    private final WarehouseOutboxPublisher publisher;

    public WarehouseOutboxDispatcher(WarehouseOutboxDispatchPort outbox, WarehouseOutboxPublisher publisher) {
        this.outbox = Objects.requireNonNull(outbox, "outbox is required");
        this.publisher = Objects.requireNonNull(publisher, "publisher is required");
    }

    public DispatchResult dispatch(String workerId, int limit, Duration lease) {
        List<WarehouseOutboxDispatchPort.ClaimedEvent> claimed = outbox.claim(workerId, limit, lease);
        int published = 0;
        int failed = 0;
        for (WarehouseOutboxDispatchPort.ClaimedEvent event : claimed) {
            try {
                publisher.publish(event);
                outbox.markPublished(event.eventId(), workerId);
                published++;
            } catch (RuntimeException failure) {
                failed++;
                try {
                    outbox.releaseForRetry(event.eventId(), workerId, failure.getMessage());
                } catch (RuntimeException releaseFailure) {
                    failure.addSuppressed(releaseFailure);
                    throw failure;
                }
            }
        }
        return new DispatchResult(claimed.size(), published, failed);
    }

    public record DispatchResult(int claimed, int published, int failed) {
        public DispatchResult {
            if (claimed < 0 || published < 0 || failed < 0 || published + failed > claimed) {
                throw new IllegalArgumentException("Invalid dispatch counts");
            }
        }
    }
}
