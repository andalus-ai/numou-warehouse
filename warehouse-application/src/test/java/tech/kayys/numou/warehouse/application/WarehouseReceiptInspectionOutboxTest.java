package tech.kayys.numou.warehouse.application;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.warehouse.domain.WarehouseWorkLine;
import tech.kayys.numou.warehouse.domain.WarehouseWorkOrder;
import tech.kayys.numou.warehouse.domain.WarehouseWorkType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class WarehouseReceiptInspectionOutboxTest {

    @Test
    void completedReceivingInspectionIsCommittedAsVersionedOutboxEventAndReplaysIdempotently() {
        InMemoryRepository repository = new InMemoryRepository();
        WarehouseExecutionService service = new WarehouseExecutionService(repository);
        WarehouseWorkOrder order = service.create("tenant-a", "create-1", "PO-100", null,
                WarehouseWorkType.RECEIVING,
                List.of(WarehouseWorkLine.planned("WH-LINE-1", "SKU-1", "EA", new BigDecimal("5"))));
        service.start("tenant-a", order.id(), "start-1");
        service.execute("tenant-a", order.id(), "WH-LINE-1", new BigDecimal("5"), null, "execute-1");
        service.complete("tenant-a", order.id(), "complete-1");

        WarehouseReceiptInspectionCommand command = new WarehouseReceiptInspectionCommand(
                "tenant-a", order.id(), "WH-LINE-1", "WH-GR-100", "PO-100", "PO-LINE-1",
                "corr-100", "inspector-1", new BigDecimal("4"), BigDecimal.ONE);

        WarehouseWorkOrder result = service.completeReceiptInspection(command);
        WarehouseWorkOrder replay = service.completeReceiptInspection(command);

        assertEquals(result.version(), replay.version());
        assertEquals(1, repository.events.stream()
                .filter(e -> WarehouseOutboxEvent.RECEIPT_INSPECTION_COMPLETED_V1.equals(e.eventType())).count());
        WarehouseOutboxEvent event = repository.events.stream()
                .filter(e -> WarehouseOutboxEvent.RECEIPT_INSPECTION_COMPLETED_V1.equals(e.eventType()))
                .findFirst().orElseThrow();
        assertEquals(result.id(), event.aggregateId());
        assertEquals(result.version(), event.aggregateVersion());
        assertTrue(event.payload().contains("\"acceptedQuantity\":\"4\""));
        assertTrue(event.payload().contains("\"rejectedQuantity\":\"1\""));
        assertTrue(event.payload().contains("\"purchaseOrderLineId\":\"PO-LINE-1\""));
        assertTrue(event.payload().contains(event.eventId()));

        WarehouseReceiptInspectionCommand conflictingReplay = new WarehouseReceiptInspectionCommand(
                "tenant-a", order.id(), "WH-LINE-1", "WH-GR-DIFFERENT", "PO-100", "PO-LINE-1",
                "corr-100", "inspector-1", new BigDecimal("4"), BigDecimal.ONE);
        assertThrows(IllegalStateException.class, () -> service.completeReceiptInspection(conflictingReplay));
        assertEquals(1, repository.events.stream()
                .filter(e -> WarehouseOutboxEvent.RECEIPT_INSPECTION_COMPLETED_V1.equals(e.eventType())).count());
    }

    @Test
    void receiptInspectionRejectsQuantityMismatchAndWrongWorkType() {
        InMemoryRepository repository = new InMemoryRepository();
        WarehouseExecutionService service = new WarehouseExecutionService(repository);
        WarehouseWorkOrder receiving = service.create("tenant-a", "create-1", "PO-100", null,
                WarehouseWorkType.RECEIVING,
                List.of(WarehouseWorkLine.planned("WH-LINE-1", "SKU-1", "EA", new BigDecimal("5"))));
        service.start("tenant-a", receiving.id(), "start-1");
        service.execute("tenant-a", receiving.id(), "WH-LINE-1", new BigDecimal("5"), null, "execute-1");
        service.complete("tenant-a", receiving.id(), "complete-1");
        WarehouseReceiptInspectionCommand mismatch = new WarehouseReceiptInspectionCommand(
                "tenant-a", receiving.id(), "WH-LINE-1", "WH-GR-100", "PO-100", "PO-LINE-1",
                "corr-100", "inspector-1", new BigDecimal("3"), BigDecimal.ONE);
        assertThrows(IllegalArgumentException.class, () -> service.completeReceiptInspection(mismatch));

        WarehouseWorkOrder picking = service.create("tenant-a", "create-2", "FUL-1", null,
                WarehouseWorkType.PICKING,
                List.of(WarehouseWorkLine.planned("PICK-LINE-1", "SKU-1", "EA", BigDecimal.ONE)));
        service.start("tenant-a", picking.id(), "start-2");
        service.execute("tenant-a", picking.id(), "PICK-LINE-1", BigDecimal.ONE, "BIN-1", "execute-2");
        service.complete("tenant-a", picking.id(), "complete-2");
        WarehouseReceiptInspectionCommand wrongType = new WarehouseReceiptInspectionCommand(
                "tenant-a", picking.id(), "PICK-LINE-1", "WH-GR-200", "PO-100", "PO-LINE-1",
                "corr-200", "inspector-1", BigDecimal.ONE, BigDecimal.ZERO);
        assertThrows(IllegalStateException.class, () -> service.completeReceiptInspection(wrongType));
    }

    private static final class InMemoryRepository implements WarehouseWorkRepository {
        private final Map<String, WarehouseWorkOrder> orders = new HashMap<>();
        private final Map<String, WarehouseCommandReceipt> receipts = new HashMap<>();
        private final List<WarehouseOutboxEvent> events = new ArrayList<>();

        @Override public Optional<WarehouseWorkOrder> find(String tenantId, String workOrderId) {
            return Optional.ofNullable(orders.get(tenantId + ":" + workOrderId));
        }

        @Override public Optional<WarehouseCommandReceipt> findReceipt(String tenantId, String commandKey) {
            return Optional.ofNullable(receipts.get(tenantId + ":" + commandKey));
        }

        @Override public WarehouseCommitResult commit(String tenantId, long expectedVersion,
                WarehouseWorkOrder candidate, String commandKey, String fingerprint,
                List<WarehouseOutboxEvent> outboxEvents) {
            String receiptKey = tenantId + ":" + commandKey;
            WarehouseCommandReceipt existing = receipts.get(receiptKey);
            if (existing != null) {
                if (!existing.fingerprint().equals(fingerprint)) {
                    throw new IllegalStateException("Command key reused with different payload");
                }
                return new WarehouseCommitResult(existing.result(), true);
            }
            WarehouseWorkOrder current = orders.get(tenantId + ":" + candidate.id());
            if (expectedVersion == 0 ? current != null : current == null || current.version() != expectedVersion) {
                throw new IllegalStateException("Optimistic version mismatch");
            }
            orders.put(tenantId + ":" + candidate.id(), candidate);
            receipts.put(receiptKey, new WarehouseCommandReceipt(tenantId, commandKey, fingerprint,
                    candidate, Instant.now()));
            events.addAll(outboxEvents);
            return new WarehouseCommitResult(candidate, false);
        }
    }
}
