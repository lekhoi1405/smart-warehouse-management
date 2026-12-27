package com.lekhoi.smart_warehouse.service;

import com.lekhoi.smart_warehouse.domain.entity.Inventory;
import com.lekhoi.smart_warehouse.domain.entity.InventoryTransaction;
import com.lekhoi.smart_warehouse.domain.entity.LowStockAlert;
import com.lekhoi.smart_warehouse.domain.entity.Product;
import com.lekhoi.smart_warehouse.domain.entity.Stocktake;
import com.lekhoi.smart_warehouse.repository.InventoryRepository;
import com.lekhoi.smart_warehouse.repository.InventoryTransactionRepository;
import com.lekhoi.smart_warehouse.repository.LowStockAlertRepository;
import com.lekhoi.smart_warehouse.repository.StocktakeRepository;
import com.lekhoi.smart_warehouse.service.LowStockAlertService;
import com.lekhoi.smart_warehouse.service.StocktakeService;
import com.lekhoi.smart_warehouse.util.constant.LowStockAlertStatusEnum;
import com.lekhoi.smart_warehouse.util.constant.ProductStatusEnum;
import com.lekhoi.smart_warehouse.util.constant.StocktakeStatusEnum;
import com.lekhoi.smart_warehouse.util.error.ExceptionCustom.IdInvalidException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit test cho LowStockAlertService – Function03, Function32–39 (Lab 2 / Lab 3, SE113).
 * Quy ước tên: functionXX_utcidYY_moTa → sheet FunctionXX, cột UTCIDYY trong Lab2_Final.xlsx;
 * functionXX_extra_moTa là test bổ sung không thuộc UTC nào.
 */
@DisplayName("LowStockAlertService – Function03, Function32–39")
class LowStockAlertServiceTest {

    @Nested
    @DisplayName("Function03 · Đồng bộ cảnh báo theo sản phẩm")
    @ExtendWith(MockitoExtension.class)
    class SynchronizeCases {
        @Mock private LowStockAlertRepository alertRepository;
        @Mock private InventoryRepository inventoryRepository;
        @InjectMocks private LowStockAlertService lowStockAlertService;

        private Product product(int threshold) {
            Product product = Product.builder().productCode("P-1").productName("Product")
                .unit("unit").status(ProductStatusEnum.ACTIVE).minStockThreshold(threshold).build();
            product.setId(1L);
            return product;
        }

        private Inventory inventory(Product product, int quantity) {
            return Inventory.builder().product(product).quantityOnHand(quantity).build();
        }

        @Test
        @DisplayName("Function03 · UTCID01 – Tồn thấp hơn ngưỡng, chưa có cảnh báo mở")
        void function03_utcid01_belowThresholdCreatesNewAlert() {
            Product product = product(5);
            Inventory inventory = inventory(product, 4);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory));
            when(alertRepository.findOpenByProductIdForUpdate(1L, LowStockAlertStatusEnum.RESOLVED)).thenReturn(List.of());

            lowStockAlertService.synchronizeForProduct(1L);

            verify(alertRepository).save(argThat(alert -> alert.getProduct() == product && alert.getQuantityAtAlert() == 4
                && alert.getStatus() == LowStockAlertStatusEnum.NEW));
        }

        @Test
        @DisplayName("Function03 · UTCID02 – Tồn bằng đúng ngưỡng")
        void function03_utcid02_atThresholdCreatesAlert() {
            Product product = product(5);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory(product, 5)));
            when(alertRepository.findOpenByProductIdForUpdate(1L, LowStockAlertStatusEnum.RESOLVED)).thenReturn(List.of());

            lowStockAlertService.synchronizeForProduct(1L);

            verify(alertRepository).save(any(LowStockAlert.class));
        }

        @Test
        @DisplayName("Function03 · UTCID03 – Tồn vượt ngưỡng, không có cảnh báo mở")
        void function03_utcid03_aboveThresholdDoesNotCreateAlert() {
            Product product = product(5);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory(product, 6)));
            when(alertRepository.findOpenByProductIdForUpdate(1L, LowStockAlertStatusEnum.RESOLVED)).thenReturn(List.of());

            lowStockAlertService.synchronizeForProduct(1L);

            verify(alertRepository, never()).save(any());
        }

        @Test
        @DisplayName("Function03 · UTCID04 – Tồn thấp nhưng đã có cảnh báo mở")
        void function03_utcid04_existingAlertPreventsDuplicate() {
            Product product = product(5);
            LowStockAlert existing = new LowStockAlert();
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory(product, 4)));
            when(alertRepository.findOpenByProductIdForUpdate(1L, LowStockAlertStatusEnum.RESOLVED)).thenReturn(List.of(existing));

            lowStockAlertService.synchronizeForProduct(1L);

            verify(alertRepository, never()).save(any());
        }

        @Test
        @DisplayName("Function03 · UTCID05 – Tồn vượt ngưỡng, có nhiều cảnh báo mở")
        void function03_utcid05_aboveThresholdResolvesAllOpenAlerts() {
            Product product = product(5);
            LowStockAlert first = new LowStockAlert();
            LowStockAlert second = new LowStockAlert();
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory(product, 8)));
            when(alertRepository.findOpenByProductIdForUpdate(1L, LowStockAlertStatusEnum.RESOLVED)).thenReturn(List.of(first, second));

            lowStockAlertService.synchronizeForProduct(1L);

            assertEquals(LowStockAlertStatusEnum.RESOLVED, first.getStatus());
            assertNotNull(first.getClosedAt());
            assertEquals(LowStockAlertStatusEnum.RESOLVED, second.getStatus());
            assertNotNull(second.getClosedAt());
        }

        @Test
        @DisplayName("Function03 · UTCID06 – Không tìm thấy tồn kho")
        void function03_utcid06_missingInventoryThrows() {
            when(inventoryRepository.findByProductIdForUpdate(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> lowStockAlertService.synchronizeForProduct(99L));
        }

        @Test
        @DisplayName("Function03 · UTCID07 – Tồn kho hoặc ngưỡng âm")
        void function03_utcid07_negativeQuantityOrThresholdThrows() {
            Product product = product(-1);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory(product, -1)));

            assertThrows(IllegalStateException.class, () -> lowStockAlertService.synchronizeForProduct(1L));

            verifyNoInteractions(alertRepository);
        }
    }

    @Nested
    @DisplayName("Function32–39 · Đồng bộ toàn bộ, truy vấn và đổi trạng thái cảnh báo")
    @ExtendWith(MockitoExtension.class)
    class AlertManagementCases {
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

        @Test
        @DisplayName("Function32 · UTCID01 – Đồng bộ danh sách tồn kho")
        void function32_utcid01_synchronizesEveryInventoryAndReturnsCount() {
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
        @DisplayName("Function32 · UTCID02 – Không có tồn kho")
        void function32_utcid02_returnsZeroWhenThereIsNoInventory() {
            when(inventoryRepository.findAll()).thenReturn(List.of());
            assertEquals(0, alertService.handleSynchronizeAll());
            verify(alertRepository, never()).save(any());
        }

        @Test
        @DisplayName("Function32 · UTCID03 – Một sản phẩm có dữ liệu tồn không hợp lệ")
        void function32_utcid03_propagatesInvalidInventoryData() {
            Product p = product(1);
            when(inventoryRepository.findAll()).thenReturn(List.of(inventory(p, -1)));
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory(p, -1)));
            assertThrows(IllegalStateException.class, () -> alertService.handleSynchronizeAll());
        }

        @Test
        @DisplayName("Function32 · UTCID04 – Nhiều sản phẩm đã sắp xếp")
        void function32_utcid04_processesMultipleProductsIndependently() {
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

        @Test
        @DisplayName("Function33 · UTCID01 – Cảnh báo tồn tại")
        void function33_utcid01_returnsAlertWithCurrentInventoryAndProductDetails() {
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
        @DisplayName("Function33 · UTCID02 – Cảnh báo không tồn tại")
        void function33_utcid02_rejectsMissingAlert() {
            when(alertRepository.findWithProductById(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> alertService.handleGetAlertById(99L));
        }

        @Test
        @DisplayName("Function33 · UTCID03 – Cảnh báo có nhưng Inventory thiếu")
        void function33_utcid03_rejectsAlertWhenRelatedInventoryIsMissing() {
            Product p = product(1);
            when(alertRepository.findWithProductById(7L)).thenReturn(Optional.of(alert(7, p, LowStockAlertStatusEnum.NEW, false)));
            when(inventoryRepository.findWithProductByProductId(1L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> alertService.handleGetAlertById(7L));
        }

        @Test
        @DisplayName("Function34 · UTCID01, UTCID06 – Lấy cảnh báo chưa RESOLVED và chưa lưu trữ / Mã sản phẩm chỉ có khoảng trắng")
        void function34_utcid01_06_normalizesBlankProductCodeAndUsesDefaultResolvedFilter() {
            when(alertRepository.findFiltered(isNull(), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of()));
            var result = alertService.handleGetAllAlerts(1, 10, null, false, false, "   ");
            assertTrue(result.getResult().isEmpty());
            verify(alertRepository).findFiltered(isNull(), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), isNull(), any());
        }

        @Test
        @DisplayName("Function34 · UTCID01 – Lấy cảnh báo chưa RESOLVED và chưa lưu trữ")
        void function34_utcid01_returnsEmptyResultWhenNoAlertMatches() {
            when(alertRepository.findFiltered(any(), any(), anyBoolean(), anyBoolean(), any(), any()))
                .thenReturn(new PageImpl<>(List.of()));
            assertTrue(alertService.handleGetAllAlerts(1, 10, null, true, false, "NONE").getResult().isEmpty());
        }

        @Test
        @DisplayName("Function34 · UTCID02 – Lọc cảnh báo theo mã sản phẩm")
        void function34_utcid02_trimsProductCodeForFilter() {
            when(alertRepository.findFiltered(isNull(), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), eq("SP-1"), any()))
                .thenReturn(new PageImpl<>(List.of()));
            alertService.handleGetAllAlerts(1, 10, null, false, false, " SP-1 ");
            verify(alertRepository).findFiltered(isNull(), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), eq("SP-1"), any());
        }

        @Test
        @DisplayName("Function34 · UTCID03 – Bao gồm cảnh báo RESOLVED và đã lưu trữ")
        void function34_utcid03_passesIncludeResolvedAndArchivedFlags() {
            when(alertRepository.findFiltered(isNull(), eq(LowStockAlertStatusEnum.RESOLVED), eq(true), eq(true), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of()));
            alertService.handleGetAllAlerts(1, 10, null, true, true, null);
            verify(alertRepository).findFiltered(isNull(), eq(LowStockAlertStatusEnum.RESOLVED), eq(true), eq(true), isNull(), any());
        }

        @Test
        @DisplayName("Function34 · UTCID04 – Lọc trạng thái NEW")
        void function34_utcid04_passesNewStatusFilter() {
            when(alertRepository.findFiltered(eq(LowStockAlertStatusEnum.NEW), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of()));
            alertService.handleGetAllAlerts(1, 10, LowStockAlertStatusEnum.NEW, false, false, null);
            verify(alertRepository).findFiltered(eq(LowStockAlertStatusEnum.NEW), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), isNull(), any());
        }

        @Test
        @DisplayName("Function34 · UTCID05 – Lọc trạng thái PROCESSING")
        void function34_utcid05_passesProcessingStatusFilter() {
            when(alertRepository.findFiltered(eq(LowStockAlertStatusEnum.PROCESSING), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of()));
            alertService.handleGetAllAlerts(1, 10, LowStockAlertStatusEnum.PROCESSING, false, false, null);
            verify(alertRepository).findFiltered(eq(LowStockAlertStatusEnum.PROCESSING), eq(LowStockAlertStatusEnum.RESOLVED), eq(false), eq(false), isNull(), any());
        }

        @Test
        @DisplayName("Function35 · UTCID01 – Đánh dấu cảnh báo chưa đọc")
        void function35_utcid01_changesNewAlertToReadAndSetsReadTimestamp() {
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
        @DisplayName("Function35 · UTCID02 – Đánh dấu đã đọc lần nữa")
        void function35_utcid02_keepsAlreadyReadAlertStable() {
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
        @DisplayName("Function35 · UTCID03 – Cảnh báo không tồn tại")
        void function35_utcid03_rejectsMissingAlert() {
            when(alertRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> alertService.handleMarkAsRead(99L));
        }

        @Test
        @DisplayName("Function36 · UTCID01 – Bỏ trạng thái đã đọc")
        void function36_utcid01_changesReadAlertToNewAndClearsReadTimestamp() {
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
        @DisplayName("Function36 · UTCID02 – Cảnh báo đã chưa đọc")
        void function36_utcid02_keepsNewAlertUnread() {
            Product p = product(1);
            LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.NEW, false);
            when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
            stubAlertInventory(p, 2);
            alertService.handleMarkAsUnread(1L);
            assertEquals(LowStockAlertStatusEnum.NEW, a.getStatus());
        }

        @Test
        @DisplayName("Function36 · UTCID03 – Cảnh báo không tồn tại")
        void function36_utcid03_rejectsMissingAlert() {
            when(alertRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> alertService.handleMarkAsUnread(99L));
        }

        // Lab4: Function37-UTCID01 - theo State Machine SRS (Bảng 3.10), cảnh báo NEW phải được xem (READ) trước khi xử lý
        @Test
        @DisplayName("Function37 · UTCID01 – Bắt đầu xử lý cảnh báo chưa đọc")
        void function37_utcid01_rejectsNewAlertUntilItHasBeenRead() {
            LowStockAlert a = alert(1, product(1), LowStockAlertStatusEnum.NEW, false);
            when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
            assertThrows(IllegalStateException.class, () -> alertService.handleStartProcessing(1L));
            assertEquals(LowStockAlertStatusEnum.NEW, a.getStatus());
        }

        @Test
        @DisplayName("Function37 · UTCID02 – Bắt đầu xử lý cảnh báo đã đọc")
        void function37_utcid02_movesReadAlertToProcessing() {
            Product p = product(1);
            LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.READ, false);
            when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
            stubAlertInventory(p, 2);
            assertEquals(LowStockAlertStatusEnum.PROCESSING, alertService.handleStartProcessing(1L).status());
        }

        @Test
        @DisplayName("Function37 · UTCID02 – Bắt đầu xử lý cảnh báo đã đọc")
        void function37_utcid02_keepsProcessingAlertStable() {
            Product p = product(1);
            LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.PROCESSING, false);
            when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
            stubAlertInventory(p, 2);
            assertEquals(LowStockAlertStatusEnum.PROCESSING, alertService.handleStartProcessing(1L).status());
        }

        @Test
        @DisplayName("Function37 · UTCID03 – Cảnh báo đã RESOLVED")
        void function37_utcid03_rejectsAlertThatIsNotReadOrProcessing() {
            LowStockAlert a = alert(1, product(1), LowStockAlertStatusEnum.RESOLVED, false);
            when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
            assertThrows(IllegalStateException.class, () -> alertService.handleStartProcessing(1L));
        }

        @Test
        @DisplayName("Function37 · UTCID04 – Cảnh báo không tồn tại")
        void function37_utcid04_rejectsMissingAlert() {
            when(alertRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> alertService.handleStartProcessing(99L));
        }

        @Test
        @DisplayName("Function38 · UTCID01 – Lưu trữ cảnh báo đang mở")
        void function38_utcid01_archivesAlert() {
            Product p = product(1);
            LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.NEW, false);
            when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
            stubAlertInventory(p, 2);
            assertTrue(alertService.handleArchiveAlert(1L).archived());
            assertTrue(a.isArchived());
        }

        @Test
        @DisplayName("Function38 · UTCID02 – Lưu trữ cảnh báo đã lưu trữ")
        void function38_utcid02_keepsAlreadyArchivedAlertArchived() {
            Product p = product(1);
            LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.READ, true);
            when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
            stubAlertInventory(p, 2);
            alertService.handleArchiveAlert(1L);
            assertTrue(a.isArchived());
        }

        @Test
        @DisplayName("Function38 · UTCID03 – Không tìm thấy cảnh báo")
        void function38_utcid03_rejectsMissingAlert() {
            when(alertRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> alertService.handleArchiveAlert(99L));
        }

        @Test
        @DisplayName("Function39 · UTCID01 – Khôi phục cảnh báo đã lưu trữ")
        void function39_utcid01_restoresArchivedAlert() {
            Product p = product(1);
            LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.NEW, true);
            when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
            stubAlertInventory(p, 2);
            assertFalse(alertService.handleRestoreAlert(1L).archived());
            assertFalse(a.isArchived());
        }

        @Test
        @DisplayName("Function39 · UTCID02 – Khôi phục cảnh báo chưa lưu trữ")
        void function39_utcid02_keepsNotArchivedAlertUnarchived() {
            Product p = product(1);
            LowStockAlert a = alert(1, p, LowStockAlertStatusEnum.READ, false);
            when(alertRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(a));
            stubAlertInventory(p, 2);
            alertService.handleRestoreAlert(1L);
            assertFalse(a.isArchived());
        }

        @Test
        @DisplayName("Function39 · UTCID03 – Cảnh báo không tồn tại")
        void function39_utcid03_rejectsMissingAlert() {
            when(alertRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> alertService.handleRestoreAlert(99L));
        }
    }
}
