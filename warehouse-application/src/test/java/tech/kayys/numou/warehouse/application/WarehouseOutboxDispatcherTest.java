package tech.kayys.numou.warehouse.application;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WarehouseOutboxDispatcherTest {

    @Test
    void publishesAndAcknowledgesClaimedEvents() {
        FakeOutbox outbox = new FakeOutbox();
        List<String> published = new ArrayList<>();
        WarehouseOutboxDispatcher dispatcher = new WarehouseOutboxDispatcher(outbox,
                event -> published.add(event.eventId()));

        WarehouseOutboxDispatcher.DispatchResult result =
                dispatcher.dispatch("worker-a", 10, Duration.ofSeconds(30));

        assertEquals(new WarehouseOutboxDispatcher.DispatchResult(1, 1, 0), result);
        assertEquals(List.of("event-1"), published);
        assertEquals(List.of("event-1"), outbox.acknowledged);
        assertTrue(outbox.retried.isEmpty());
    }

    @Test
    void releasesFailedDeliveryForRetryWithoutAcknowledging() {
        FakeOutbox outbox = new FakeOutbox();
        WarehouseOutboxDispatcher dispatcher = new WarehouseOutboxDispatcher(outbox,
                event -> { throw new IllegalStateException("broker unavailable"); });

        WarehouseOutboxDispatcher.DispatchResult result =
                dispatcher.dispatch("worker-a", 10, Duration.ofSeconds(30));

        assertEquals(new WarehouseOutboxDispatcher.DispatchResult(1, 0, 1), result);
        assertTrue(outbox.acknowledged.isEmpty());
        assertEquals(List.of("event-1"), outbox.retried);
        assertEquals("broker unavailable", outbox.lastError);
    }

    private static final class FakeOutbox implements WarehouseOutboxDispatchPort {
        private final List<String> acknowledged = new ArrayList<>();
        private final List<String> retried = new ArrayList<>();
        private String lastError;

        @Override public List<ClaimedEvent> claim(String workerId, int limit, Duration lease) {
            return List.of(new ClaimedEvent("event-1", "tenant-a", "work-1", 4,
                    WarehouseOutboxEvent.RECEIPT_INSPECTION_COMPLETED_V1, "{ }",
                    Instant.parse("2026-12-31T00:00:00Z"), 1, workerId, Instant.now().plus(lease)));
        }

        @Override public void markPublished(String eventId, String workerId) {
            acknowledged.add(eventId);
        }

        @Override public void releaseForRetry(String eventId, String workerId, String error) {
            retried.add(eventId);
            lastError = error;
        }
    }
}
