package tech.kayys.numou.warehouse.application;

import java.math.BigDecimal;
import java.util.Objects;

/** Command to publish an inspected result for one completed receiving work line. */
public record WarehouseReceiptInspectionCommand(
        String tenantId,
        String workOrderId,
        String warehouseLineId,
        String receiptId,
        String purchaseOrderId,
        String purchaseOrderLineId,
        String correlationId,
        String inspectorId,
        BigDecimal acceptedQuantity,
        BigDecimal rejectedQuantity) {
    public WarehouseReceiptInspectionCommand {
        tenantId = required(tenantId, "tenantId");
        workOrderId = required(workOrderId, "workOrderId");
        warehouseLineId = required(warehouseLineId, "warehouseLineId");
        receiptId = required(receiptId, "receiptId");
        purchaseOrderId = required(purchaseOrderId, "purchaseOrderId");
        purchaseOrderLineId = required(purchaseOrderLineId, "purchaseOrderLineId");
        correlationId = required(correlationId, "correlationId");
        inspectorId = required(inspectorId, "inspectorId");
        Objects.requireNonNull(acceptedQuantity, "acceptedQuantity is required");
        Objects.requireNonNull(rejectedQuantity, "rejectedQuantity is required");
        if (acceptedQuantity.signum() < 0 || rejectedQuantity.signum() < 0
                || acceptedQuantity.add(rejectedQuantity).signum() <= 0) {
            throw new IllegalArgumentException("Accepted and rejected quantities must be non-negative with a positive total");
        }
    }

    /** Receipt ID plus Warehouse line is the stable command idempotency scope. */
    public String idempotencyKey() {
        return "receipt-inspection:" + workOrderId + ":" + warehouseLineId;
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " is required");
        return value.trim();
    }
}
