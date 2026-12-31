package tech.kayys.numou.warehouse.application;

import tech.kayys.numou.warehouse.domain.WarehouseWorkLine;
import tech.kayys.numou.warehouse.domain.WarehouseWorkOrder;

import java.time.Instant;
import java.util.UUID;

/** Persist this event atomically with warehouse state and command receipt. */
public record WarehouseOutboxEvent(String eventId, String tenantId, String aggregateId,
                                   long aggregateVersion, String eventType, String payload,
                                   Instant occurredAt) {
    public static final String RECEIPT_INSPECTION_COMPLETED_V1 =
            "warehouse.receipt-inspection-completed.v1";

    public static WarehouseOutboxEvent changed(String tenant, String id, long version,
                                                String type, String from, String to) {
        String payload = "{\"type\":\"" + json(type) + "\",\"previousStatus\":\"" + json(from) + "\",\"nextStatus\":\"" + json(to) + "\"}";
                + json(from) + "\\",\\"nextStatus\\":\\"" + json(to) + "\\"}";
        return new WarehouseOutboxEvent(UUID.randomUUID().toString(), tenant, id, version,
                "warehouse.work-state-changed.v1", payload, Instant.now());
    }

    /**
     * Emits the stable public receipt result schema. The event ID is generated once and
     * persisted in the same transaction as the receiving work revision and command receipt.
     */
    public static WarehouseOutboxEvent receiptInspectionCompleted(
            WarehouseWorkOrder order, WarehouseWorkLine line, WarehouseReceiptInspectionCommand command) {
        String eventId = UUID.randomUUID().toString();
        Instant occurredAt = Instant.now();
        String payload = "{\"type\":\"" + json(type) + "\",\"previousStatus\":\"" + json(from) + "\",\"nextStatus\":\"" + json(to) + "\"}";
                + "\"eventId\":\"" + json(eventId) + "\",
                + "\"eventType\":\"" + RECEIPT_INSPECTION_COMPLETED_V1 + "\",
                + "\"schemaVersion\":1,
                + "\"tenantId\":\"" + json(order.tenantId()) + "\",
                + "\"correlationId\":\"" + json(command.correlationId()) + "\",
                + "\"occurredAt\":\"" + occurredAt + "\",
                + "\"warehouseWorkOrderId\":\"" + json(order.id()) + "\",
                + "\"warehouseLineId\":\"" + json(line.lineId()) + "\",
                + "\"warehouseReceiptId\":\"" + json(command.receiptId()) + "\",
                + "\"purchaseOrderId\":\"" + json(command.purchaseOrderId()) + "\",
                + "\"purchaseOrderLineId\":\"" + json(command.purchaseOrderLineId()) + "\",
                + "\"itemReference\":\"" + json(line.itemReference()) + "\",
                + "\"unitOfMeasure\":\"" + json(line.uom()) + "\",
                + "\"acceptedQuantity\":" + command.acceptedQuantity().toPlainString() + ","
                + "\"rejectedQuantity\":" + command.rejectedQuantity().toPlainString() + ","
                + "\"inspectorId\":\"" + json(command.inspectorId()) + "\""
                + "}";
        return new WarehouseOutboxEvent(eventId, order.tenantId(), order.id(), order.version(),
                RECEIPT_INSPECTION_COMPLETED_V1, payload, occurredAt);
    }

    private static String json(String value) {
        StringBuilder escaped = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                case '\b' -> escaped.append("\\b");
                case '\f' -> escaped.append("\\f");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (c < 0x20) escaped.append(String.format("\\u%04x", (int) c));
                    else escaped.append(c);
                }
            }
        }
        return escaped.toString();
    }
}
