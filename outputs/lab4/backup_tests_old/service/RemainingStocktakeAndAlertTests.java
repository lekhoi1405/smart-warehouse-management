package com.lekhoi.smart_warehouse.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.lekhoi.smart_warehouse.domain.entity.Inventory;
import com.lekhoi.smart_warehouse.domain.entity.InventoryTransaction;
import com.lekhoi.smart_warehouse.domain.entity.LowStockAlert;
import com.lekhoi.smart_warehouse.domain.entity.Product;
import com.lekhoi.smart_warehouse.domain.entity.Stocktake;
import com.lekhoi.smart_warehouse.repository.InventoryRepository;
import com.lekhoi.smart_warehouse.repository.InventoryTransactionRepository;
import com.lekhoi.smart_warehouse.repository.LowStockAlertRepository;
import com.lekhoi.smart_warehouse.repository.StocktakeRepository;
import com.lekhoi.smart_warehouse.service.StocktakeService;
import com.lekhoi.smart_warehouse.service.LowStockAlertService;
import com.lekhoi.smart_warehouse.util.constant.LowStockAlertStatusEnum;
import com.lekhoi.smart_warehouse.util.constant.StocktakeStatusEnum;
import com.lekhoi.smart_warehouse.util.error.ExceptionCustom.IdInvalidException;

@ExtendWith(MockitoExtension.class)
class RemainingStocktakeAndAlertTests {

    @Mock StocktakeRepository stocktakeRepository;
    @Mock InventoryRepository inventoryRepository;
    @Mock InventoryTransactionRepository transactionRepository;
    @Mock LowStockAlertService lowStockAlertService;
    @Mock AuthorityService authorityService;
    @InjectMocks StocktakeService stocktakeService;

    @Mock LowStockAlertRepository alertRepository;
    @InjectMocks LowStockAlertService alertService;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("tester", "n/a"));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private Product product(long id) {
        Product p = new Product();
        p.setId(id);
        p.setProductCode("SP-" + id);
        p.setProductName("Product " + id);
        p.setMinStockThreshold(5);
        return p;
    }

    private Inventory inventory(Product p, int quantity) {
        Inventory i = new Inventory();
        i.setProduct(p);
        i.setQuantityOnHand(quantity);
        return i;
    }

    private LowStockAlert alert(long id, Product p, LowStockAlertStatusEnum status, boolean archived) {
        LowStockAlert a = new LowStockAlert();
        a.setId(id);
        a.setProduct(p);
        a.setStatus(status);
        a.setArchived(archived);
        a.setQuantityAtAlert(2);
        a.setThresholdAtAlert(5);
        a.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        return a;
    }

    private void stubAlertInventory(Product p, int quantity) {
        when(inventoryRepository.findWithProductByProductId(p.getId()))
            .thenReturn(Optional.of(inventory(p, quantity)));
    }

    // Function31: StocktakeService.handleGetTransactions
    @Test
    void function31_returnsMappedTransactionsWhenStocktakeAndHistoryExist() {
        Product p = product(1);
        Stocktake stocktake = new Stocktake();
        stocktake.setId(10L);
        InventoryTransaction transaction = new InventoryTransaction();
        transaction.setId(100L);
        transaction.setProduct(p);
        transaction.setQuantityBefore(10);
        transaction.setQuantityAfter(7);
        transaction.setQuantityChange(-3);
        transaction.setCreatedAt(Instant.parse("2026-01-02T00:00:00Z"));
        com.lekhoi.smart_warehouse.domain.entity.StocktakeDetail detail =
            new com.lekhoi.smart_warehouse.domain.entity.StocktakeDetail();
        detail.setId(20L);
        detail.setStocktake(stocktake);
        transaction.setStocktakeDetail(detail);
        when(stocktakeRepository.existsById(10L)).thenReturn(true);
        when(transactionRepository.findByStocktakeId(10L)).thenReturn(List.of(transaction));

        var result = stocktakeService.handleGetTransactions(10L);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).productId());
        assertEquals("SP-1", result.get(0).productCode());
        assertEquals(10, result.get(0).quantityBefore());
        assertEquals(7, result.get(0).quantityAfter());
        assertEquals(-3, result.get(0).quantityChange());
    }

    @Test
    void function31_returnsEmptyListWhenStocktakeHasNoTransactions() {
        when(stocktakeRepository.existsById(10L)).thenReturn(true);
        when(transactionRepository.findByStocktakeId(10L)).thenReturn(List.of());
        assertTrue(stocktakeService.handleGetTransactions(10L).isEmpty());
    }

    @Test
    void function31_rejectsUnknownStocktake() {
        when(stocktakeRepository.existsById(99L)).thenReturn(false);
        assertThrows(IdInvalidException.class, () -> stocktakeService.handleGetTransactions(99L));
        verify(transactionRepository, never()).findByStocktakeId(any());
    }

    // Function32: LowStockAlertService.handleSynchronizeAll
    @Test
    void function32_synchronizesEveryInventoryAndReturnsCount() {
        Product p1 = product(1), p2 = product(2);
        when(inventoryRepository.findAll()).thenReturn(List.of(inventory(p2, 10), inventory(p1, 0)));
        when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory(p1, 0)));
        when(inventoryRepository.findByProductIdForUpdate(2L)).thenReturn(Optional.of(inventory(p2, 10)));
        when(alertRepository.findOpenByProductIdForUpdate(anyLong(), eq(LowStockAlertStatusEnum.RESOLVED)))
            .thenReturn(List.of());

        int count = alertService.handleSynchronizeAll();

        assertEquals(2, count);
        verify(inventoryRepository).findByProductIdForUpdate(1L);
        verify(inventoryRepository).findByProductIdForUpdate(2L);
        verify(alertRepository).save(argThat(a -> a.getProduct().getId().equals(1L)));
        verify(alertRepository, never()).save(argThat(a -> a.getProduct().getId().equals(2L)));
    }

    @Test
    void function32_returnsZeroWhenThereIsNoInventory() {
        when(inventoryRepository.findAll()).thenReturn(List.of());
        assertEquals(0, alertService.handleSynchronizeAll());
        verify(alertRepository, never()).save(any());
    }

    @Test
    void function32_propagatesInvalidInventoryData() {
        Product p = product(1);
        when(inventoryRepository.findAll()).thenReturn(List.of(inventory(p, -1)));
        when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory(p, -1)));
        assertThrows(IllegalStateException.class, () -> alertService.handleSynchronizeAll());
    }

    @Test
    void function32_processesMultipleProductsIndependently() {
        Product p1 = product(1), p2 = product(2), p3 = product(3);
        when(inventoryRepository.findAll()).thenReturn(List.of(inventory(p3, 8), inventory(p2, 1), inventory(p1, 9)));
        when(inventoryRepository.findByProductIdForUpdate(anyLong())).thenAnswer(inv -> {
            long id = inv.getArgument(0);
            return Optional.of(inventory(id == 2 ? p2 : id == 1 ? p1 : p3, id == 2 ? 1 : 8));
        });
        when(alertRepository.findOpenByProductIdForUpdate(anyLong(), any())).thenReturn(List.of());

        assertEquals(3, alertService.handleSynchronizeAll());
        verify(inventoryRepository, times(3)).findByProductIdForUpdate(anyLong());
    }

    // Function33: LowStockAlertService.handleGetAlertById
    @Test
    void function33_returnsAlertWithCurrentInventoryAndProductDetails() {
        Product p = product(1);
        LowStockAlert a = alert(7, p, LowStockAlertStatusEnum.NEW, false);
        when(alertRepository.findWithProductById(7L)).thenReturn(Optional.of(a));
        stubAlertInventory(p, 3);

        var response = alertService.handleGetAlertById(7L);

        assertEquals(7L, response.id());
        assertEquals("SP-1", response.productCode());
        assertEquals(3, response.currentQuantity());
        assertEquals(LowStockAlertStatusEnum.NEW, response.status());
    }

    @Test
    void function33_rejectsMissingAlert() {
        when(alertRepository.findWithProductById(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> alertService.handleGetAlertById(99L));
    }

    @Test
    void function33_rejectsAlertWhenRelatedInventoryIsMissing() {
        Product p = product(1);
        when(alertRepository.findWithProductById(7L)).thenReturn(Optional.of(alert(7, p, LowStockAlertStatusEnum.NEW, false)));
        when(inventoryRepository.findWithProductByProductId(1L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> alertService.handleGetAlertById(7L));
    }

    // Function34: LowStockAlertService.handleGetAllAlerts
    @Test
    void function34_normalizesBlankProductCodeAndUsesDefaultResolvedFilter() {
        when(alertRepository.findFiltered(isNull(), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), isNull(), any()))
            .thenReturn(new PageImpl<>(List.of()));
        var result = alertService.handleGetAllAlerts(1, 10, null, false, false, "   ");
        assertTrue(result.getResult().isEmpty());
        verify(alertRepository).findFiltered(isNull(), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), isNull(), any());
    }

    @Test
    void function34_trimsProductCodeForFilter() {
        when(alertRepository.findFiltered(isNull(), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), eq("SP-1"), any()))
            .thenReturn(new PageImpl<>(List.of()));
        alertService.handleGetAllAlerts(1, 10, null, false, false, " SP-1 ");
        verify(alertRepository).findFiltered(isNull(), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), eq("SP-1"), any());
    }

    @Test
    void function34_passesIncludeResolvedAndArchivedFlags() {
        when(alertRepository.findFiltered(isNull(), eq(LowStockAlertStatusEnum.RESOLVED), eq(true), eq(true), isNull(), any()))
            .thenReturn(new PageImpl<>(List.of()));
        alertService.handleGetAllAlerts(1, 10, null, true, true, null);
        verify(alertRepository).findFiltered(isNull(), eq(LowStockAlertStatusEnum.RESOLVED), eq(true), eq(true), isNull(), any());
    }

    @Test
    void function34_passesNewStatusFilter() {
        when(alertRepository.findFiltered(eq(LowStockAlertStatusEnum.NEW), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), isNull(), any()))
            .thenReturn(new PageImpl<>(List.of()));
        alertService.handleGetAllAlerts(1, 10, LowStockAlertStatusEnum.NEW, false, false, null);
        verify(alertRepository).findFiltered(eq(LowStockAlertStatusEnum.NEW), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), isNull(), any());
    }

    @Test
    void function34_passesProcessingStatusFilter() {
        when(alertRepository.findFiltered(eq(LowStockAlertStatusEnum.PROCESSING), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), isNull(), any()))
            .thenReturn(new PageImpl<>(List.of()));
        alertService.handleGetAllAlerts(1, 10, LowStockAlertStatusEnum.PROCESSING, false, false, null);
        verify(alertRepository).findFiltered(eq(LowStockAlertStatusEnum.PROCESSING), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), isNull(), any());
    }

    @Test
    void function34_returnsEmptyResultWhenNoAlertMatches() {
        when(alertRepository.findFiltered(any(), any(), anyBoolean(), anyBoolean(), any(), any()))
            .thenReturn(new PageImpl<>(List.of()));
        assertTrue(alertService.handleGetAllAlerts(1, 10, null, true, false, "NONE").getResult().isEmpty());
    }

    // Function35: LowStockAlertService.handleMarkAsRead
    @Test
    void function35_changesNewAlertToReadAndSetsReadTimestamp() {
        Product p = product(1);
        LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.NEW, false);
        when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        stubAlertInventory(p, 2);
        var response = alertService.handleMarkAsRead(1L);
        assertEquals(LowStockAlertStatusEnum.READ, a.getStatus());
        assertNotNull(a.getReadAt());
        assertEquals(LowStockAlertStatusEnum.READ, response.status());
    }

    @Test
    void function35_keepsAlreadyReadAlertStable() {
        Product p = product(1);
        LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.READ, false);
        Instant readAt = Instant.parse("2026-02-01T00:00:00Z");
        a.setReadAt(readAt);
        when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        stubAlertInventory(p, 2);
        alertService.handleMarkAsRead(1L);
        assertEquals(LowStockAlertStatusEnum.READ, a.getStatus());
        assertEquals(readAt, a.getReadAt());
    }

    @Test
    void function35_rejectsMissingAlert() {
        when(alertRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> alertService.handleMarkAsRead(99L));
    }

    // Function36: LowStockAlertService.handleMarkAsUnread
    @Test
    void function36_changesReadAlertToNewAndClearsReadTimestamp() {
        Product p = product(1);
        LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.READ, false);
        a.setReadAt(Instant.now());
        when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        stubAlertInventory(p, 2);
        alertService.handleMarkAsUnread(1L);
        assertEquals(LowStockAlertStatusEnum.NEW, a.getStatus());
        assertNull(a.getReadAt());
    }

    @Test
    void function36_keepsNewAlertUnread() {
        Product p = product(1);
        LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.NEW, false);
        when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        stubAlertInventory(p, 2);
        alertService.handleMarkAsUnread(1L);
        assertEquals(LowStockAlertStatusEnum.NEW, a.getStatus());
    }

    @Test
    void function36_rejectsMissingAlert() {
        when(alertRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> alertService.handleMarkAsUnread(99L));
    }

    // Function37: LowStockAlertService.handleStartProcessing
    @Test
    void function37_movesReadAlertToProcessing() {
        Product p = product(1);
        LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.READ, false);
        when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        stubAlertInventory(p, 2);
        assertEquals(LowStockAlertStatusEnum.PROCESSING, alertService.handleStartProcessing(1L).status());
    }

    @Test
    void function37_keepsProcessingAlertStable() {
        Product p = product(1);
        LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.PROCESSING, false);
        when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        stubAlertInventory(p, 2);
        assertEquals(LowStockAlertStatusEnum.PROCESSING, alertService.handleStartProcessing(1L).status());
    }

    @Test
    void function37_rejectsAlertThatIsNotReadOrProcessing() {
        LowStockAlert a = alert(1, product(1), LowStockAlertStatusEnum.RESOLVED, false);
        when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        assertThrows(IllegalStateException.class, () -> alertService.handleStartProcessing(1L));
    }

    @Test
    void function37_rejectsMissingAlert() {
        when(alertRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> alertService.handleStartProcessing(99L));
    }

    // Lab4: Function37-UTCID01 - theo State Machine SRS (Bảng 3.10), cảnh báo NEW phải được xem (READ) trước khi xử lý
    @Test
    void function37_rejectsNewAlertUntilItHasBeenRead() {
        LowStockAlert a = alert(1, product(1), LowStockAlertStatusEnum.NEW, false);
        when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        assertThrows(IllegalStateException.class, () -> alertService.handleStartProcessing(1L));
        assertEquals(LowStockAlertStatusEnum.NEW, a.getStatus());
    }

    // Function38: LowStockAlertService.handleArchiveAlert
    @Test
    void function38_archivesAlert() {
        Product p = product(1);
        LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.NEW, false);
        when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        stubAlertInventory(p, 2);
        assertTrue(alertService.handleArchiveAlert(1L).archived());
        assertTrue(a.isArchived());
    }

    @Test
    void function38_keepsAlreadyArchivedAlertArchived() {
        Product p = product(1);
        LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.READ, true);
        when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        stubAlertInventory(p, 2);
        alertService.handleArchiveAlert(1L);
        assertTrue(a.isArchived());
    }

    @Test
    void function38_rejectsMissingAlert() {
        when(alertRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> alertService.handleArchiveAlert(99L));
    }

    // Function39: LowStockAlertService.handleRestoreAlert
    @Test
    void function39_restoresArchivedAlert() {
        Product p = product(1);
        LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.NEW, true);
        when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        stubAlertInventory(p, 2);
        assertFalse(alertService.handleRestoreAlert(1L).archived());
        assertFalse(a.isArchived());
    }

    @Test
    void function39_keepsNotArchivedAlertUnarchived() {
        Product p = product(1);
        LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.READ, false);
        when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
        stubAlertInventory(p, 2);
        alertService.handleRestoreAlert(1L);
        assertFalse(a.isArchived());
    }

    @Test
    void function39_rejectsMissingAlert() {
        when(alertRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
        assertThrows(IdInvalidException.class, () -> alertService.handleRestoreAlert(99L));
    }
}
