package tech.kayys.numou.warehouse.integration.inventory;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.inventory.application.TenantScopedInventoryService;
import tech.kayys.numou.inventory.domain.inventory.*;
import tech.kayys.numou.inventory.domain.reservation.*;
import tech.kayys.numou.inventory.spi.InventoryRepository;
import tech.kayys.numou.warehouse.application.InventoryWarehouseGateway;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class TenantScopedInventoryWarehouseGatewayTest {

    @Test
    void receiveAndReservedIssueUseTenantScopedOperationSpecificCommandKeys() {
        ItemId itemId = ItemId.generate();
        WarehouseId warehouseId = WarehouseId.generate();
        InventoryReservation reservation = new InventoryReservation(
                ReservationId.generate(), "tenant-a", itemId, warehouseId, null,
                BigDecimal.ONE, "EA", ReservationStatus.ACTIVE, "fulfillment-line",
                Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-01-01T00:10:00Z"), 1);
        List<InventoryCommandKey> observedKeys = new ArrayList<>();
        InventoryRepository repository = (InventoryRepository) Proxy.newProxyInstance(
                InventoryRepository.class.getClassLoader(),
                new Class<?>[]{InventoryRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "saveMovementIdempotently" -> {
                        observedKeys.add((InventoryCommandKey) args[0]);
                        yield args[1];
                    }
                    case "findReservation" -> reservation;
                    case "findByItemAndWarehouse", "findByItem", "findReservations" -> List.of();
                    case "postReservedIssue" -> {
                        observedKeys.add((InventoryCommandKey) args[0]);
                        yield args[2];
                    }
                    case "toString" -> "WarehouseInventoryTestRepository";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> null;
                });
        TenantScopedInventoryService inventory = new TenantScopedInventoryService(tenant -> {
            assertEquals("tenant-a", tenant);
            return repository;
        });
        InventoryWarehouseGateway gateway = new TenantScopedInventoryWarehouseGateway(inventory);

        gateway.receive("tenant-a", itemId.value(), warehouseId.value(), BigDecimal.ONE,
                new BigDecimal("2.00"), "IDR", "receipt-1", "receive-key",
                "work-order-1", "line-1");
        gateway.issueReserved("tenant-a", reservation.id().value(), itemId.value(), warehouseId.value(),
                BigDecimal.ONE, "IDR", "pick-1", "issue-key", "work-order-1", "line-1");

        assertEquals(2, observedKeys.size());
        assertEquals("tenant:tenant-a:warehouse:work-order-1:line-1:receive", observedKeys.get(0).scope());
        assertEquals("receive-key", observedKeys.get(0).key());
        assertEquals("tenant:tenant-a:warehouse:work-order-1:line-1:issue-reserved", observedKeys.get(1).scope());
        assertEquals("issue-key", observedKeys.get(1).key());
    }

    @Test
    void rejectsBlankTenantAndCommandIdentityBeforeCallingInventory() {
        AtomicReference<Boolean> providerCalled = new AtomicReference<>(false);
        TenantScopedInventoryService inventory = new TenantScopedInventoryService(tenant -> {
            providerCalled.set(true);
            throw new AssertionError("Inventory provider must not be called for invalid input");
        });
        InventoryWarehouseGateway gateway = new TenantScopedInventoryWarehouseGateway(inventory);

        assertThrows(IllegalArgumentException.class, () -> gateway.receive(
                " ", "item-1", "warehouse-1", BigDecimal.ONE, BigDecimal.ONE,
                "IDR", "receipt", "key", "work-order", "line"));
        assertThrows(IllegalArgumentException.class, () -> gateway.receive(
                "tenant-a", "item-1", "warehouse-1", BigDecimal.ONE, BigDecimal.ONE,
                "IDR", "receipt", "key", " ", "line"));
        assertFalse(providerCalled.get());
    }
}
