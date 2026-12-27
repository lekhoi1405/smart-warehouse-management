package com.lekhoi.smart_warehouse.service;

import com.lekhoi.smart_warehouse.domain.dto.StocktakeDTO;
import com.lekhoi.smart_warehouse.domain.entity.Inventory;
import com.lekhoi.smart_warehouse.domain.entity.InventoryTransaction;
import com.lekhoi.smart_warehouse.domain.entity.LowStockAlert;
import com.lekhoi.smart_warehouse.domain.entity.Product;
import com.lekhoi.smart_warehouse.domain.entity.Stocktake;
import com.lekhoi.smart_warehouse.domain.entity.StocktakeDetail;
import com.lekhoi.smart_warehouse.repository.InventoryRepository;
import com.lekhoi.smart_warehouse.repository.InventoryTransactionRepository;
import com.lekhoi.smart_warehouse.repository.LowStockAlertRepository;
import com.lekhoi.smart_warehouse.repository.StocktakeRepository;
import com.lekhoi.smart_warehouse.service.AuthorityService;
import com.lekhoi.smart_warehouse.service.LowStockAlertService;
import com.lekhoi.smart_warehouse.service.StocktakeService;
import com.lekhoi.smart_warehouse.util.constant.InventoryTransactionTypeEnum;
import com.lekhoi.smart_warehouse.util.constant.LowStockAlertStatusEnum;
import com.lekhoi.smart_warehouse.util.constant.ProductStatusEnum;
import com.lekhoi.smart_warehouse.util.constant.StocktakeStatusEnum;
import com.lekhoi.smart_warehouse.util.error.ExceptionCustom.IdInvalidException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.when;

/**
 * Unit test cho StocktakeService – Function02, Function26–31 (Lab 2 / Lab 3, SE113).
 * Quy ước tên: functionXX_utcidYY_moTa → sheet FunctionXX, cột UTCIDYY trong Lab2_Final.xlsx;
 * functionXX_extra_moTa là test bổ sung không thuộc UTC nào.
 */
@DisplayName("StocktakeService – Function02, Function26–31")
class StocktakeServiceTest {

    @Nested
    @DisplayName("Function02 · Xác nhận kiểm kê")
    @ExtendWith(MockitoExtension.class)
    class ConfirmCases {
        @Mock private StocktakeRepository stocktakeRepository;
        @Mock private InventoryRepository inventoryRepository;
        @Mock private InventoryTransactionRepository transactionRepository;
        @Mock private LowStockAlertService lowStockAlertService;
        @Mock private AuthorityService authorityService;
        @InjectMocks private StocktakeService stocktakeService;

        private Product product(long id) {
            Product product = Product.builder().productCode("P-" + id).productName("Product " + id)
                .unit("unit").status(ProductStatusEnum.ACTIVE).minStockThreshold(2).build();
            product.setId(id);
            return product;
        }

        private Inventory inventory(Product product, int quantity) {
            return Inventory.builder().product(product).quantityOnHand(quantity).build();
        }

        private Stocktake stocktake(int actual, int snapshot) {
            Stocktake stocktake = new Stocktake();
            stocktake.setId(2L);
            stocktake.setStocktakeCode("ST-2");
            stocktake.setStocktakeDate(LocalDate.of(2025, 1, 1));
            stocktake.setCreatedBy(8L);
            stocktake.setStatus(StocktakeStatusEnum.DRAFT);
            Product product = product(1);
            StocktakeDetail detail = new StocktakeDetail();
            detail.setId(20L);
            detail.setStocktake(stocktake);
            detail.setProduct(product);
            detail.setQuantitySystem(snapshot);
            detail.setQuantityActual(actual);
            detail.setQuantityDifference(actual - snapshot);
            stocktake.getDetails().add(detail);
            return stocktake;
        }

        private void stubStocktake(Stocktake stocktake) {
            when(stocktakeRepository.findByIdForUpdate(stocktake.getId())).thenReturn(Optional.of(stocktake));
        }

        @Test
        @DisplayName("Function02 · UTCID01 – Kiểm kê thực tế lớn hơn hệ thống")
        void function02_utcid01_actualGreaterThanSystemCreatesPositiveAdjustment() {
            Stocktake stocktake = stocktake(12, 10);
            Inventory inventory = inventory(stocktake.getDetails().get(0).getProduct(), 10);
            stubStocktake(stocktake);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory));

            stocktakeService.handleConfirmStocktake(2L);

            ArgumentCaptor<InventoryTransaction> captor = ArgumentCaptor.forClass(InventoryTransaction.class);
            verify(transactionRepository).save(captor.capture());
            assertEquals(12, inventory.getQuantityOnHand());
            assertEquals(2, captor.getValue().getQuantityChange());
            assertEquals(InventoryTransactionTypeEnum.ADJUSTMENT, captor.getValue().getTransactionType());
            assertEquals(StocktakeStatusEnum.COMPLETED, stocktake.getStatus());
            verify(lowStockAlertService).synchronizeForProduct(1L);
        }

        @Test
        @DisplayName("Function02 · UTCID02 – Kiểm kê thực tế nhỏ hơn hệ thống")
        void function02_utcid02_actualLessThanSystemCreatesNegativeAdjustment() {
            Stocktake stocktake = stocktake(8, 10);
            Inventory inventory = inventory(stocktake.getDetails().get(0).getProduct(), 10);
            stubStocktake(stocktake);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory));

            stocktakeService.handleConfirmStocktake(2L);

            assertEquals(8, inventory.getQuantityOnHand());
            verify(transactionRepository).save(argThat(transaction -> transaction.getQuantityChange() == -2 && transaction.getQuantityAfter() == 8));
        }

        @Test
        @DisplayName("Function02 · UTCID03 – Số đếm bằng tồn hệ thống")
        void function02_utcid03_equalCountsCompletesWithoutAdjustment() {
            Stocktake stocktake = stocktake(10, 10);
            Inventory inventory = inventory(stocktake.getDetails().get(0).getProduct(), 10);
            stubStocktake(stocktake);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory));

            stocktakeService.handleConfirmStocktake(2L);

            verify(transactionRepository, never()).save(any());
            assertEquals(10, inventory.getQuantityOnHand());
            assertEquals(StocktakeStatusEnum.COMPLETED, stocktake.getStatus());
            verify(lowStockAlertService).synchronizeForProduct(1L);
        }

        @Test
        @DisplayName("Function02 · UTCID04 – Không tìm thấy phiếu kiểm kê")
        void function02_utcid04_missingStocktakeThrows() {
            when(stocktakeRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> stocktakeService.handleConfirmStocktake(99L));
            verifyNoInteractions(inventoryRepository, transactionRepository);
        }

        @Test
        @DisplayName("Function02 · UTCID05 – Phiếu không ở DRAFT")
        void function02_utcid05_wrongStatusThrows() {
            Stocktake stocktake = stocktake(10, 10);
            stocktake.setStatus(StocktakeStatusEnum.COMPLETED);
            stubStocktake(stocktake);
            assertThrows(IllegalStateException.class, () -> stocktakeService.handleConfirmStocktake(2L));
            verifyNoInteractions(inventoryRepository, transactionRepository);
        }

        @Test
        @DisplayName("Function02 · UTCID06 – Phiếu không có chi tiết")
        void function02_utcid06_emptyDetailsThrows() {
            Stocktake stocktake = new Stocktake();
            stocktake.setId(2L);
            stocktake.setStatus(StocktakeStatusEnum.DRAFT);
            stocktake.setDetails(new ArrayList<>());
            stubStocktake(stocktake);
            assertThrows(IllegalStateException.class, () -> stocktakeService.handleConfirmStocktake(2L));
            verifyNoInteractions(inventoryRepository, transactionRepository);
        }

        @Test
        @DisplayName("Function02 · UTCID07 – Inventory không tìm thấy")
        void function02_utcid07_missingInventoryThrows() {
            Stocktake stocktake = stocktake(10, 10);
            stubStocktake(stocktake);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> stocktakeService.handleConfirmStocktake(2L));
            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Function02 · UTCID08 – Tồn đã thay đổi từ lúc tạo phiếu")
        void function02_utcid08_changedSnapshotThrows() {
            Stocktake stocktake = stocktake(10, 9);
            Inventory inventory = inventory(stocktake.getDetails().get(0).getProduct(), 10);
            stubStocktake(stocktake);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory));
            assertThrows(IllegalStateException.class, () -> stocktakeService.handleConfirmStocktake(2L));
            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Function02 · UTCID09 – Số lượng thực tế hoặc tồn âm")
        void function02_utcid09_negativeInventoryIsRejected() {
            Stocktake stocktake = stocktake(10, 10);
            Inventory inventory = inventory(stocktake.getDetails().get(0).getProduct(), -1);
            stubStocktake(stocktake);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory));
            assertThrows(IllegalStateException.class, () -> stocktakeService.handleConfirmStocktake(2L));
            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Function02 · UTCID10 – Chênh lệch lưu không khớp")
        void function02_utcid10_inconsistentDifferenceThrows() {
            Stocktake stocktake = stocktake(12, 10);
            stocktake.getDetails().get(0).setQuantityDifference(99);
            Inventory inventory = inventory(stocktake.getDetails().get(0).getProduct(), 10);
            stubStocktake(stocktake);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory));
            assertThrows(IllegalStateException.class, () -> stocktakeService.handleConfirmStocktake(2L));
            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Function02 · UTCID11 – Nhiều chi tiết; lệch và không lệch")
        void function02_utcid11_multipleLinesAdjustsEachProduct() {
            Stocktake stocktake = stocktake(12, 10);
            Product secondProduct = product(2);
            StocktakeDetail second = new StocktakeDetail();
            second.setStocktake(stocktake);
            second.setProduct(secondProduct);
            second.setQuantitySystem(4);
            second.setQuantityActual(6);
            second.setQuantityDifference(2);
            stocktake.getDetails().add(second);
            Inventory firstInventory = inventory(stocktake.getDetails().get(0).getProduct(), 10);
            Inventory secondInventory = inventory(secondProduct, 4);
            stubStocktake(stocktake);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(firstInventory));
            when(inventoryRepository.findByProductIdForUpdate(2L)).thenReturn(Optional.of(secondInventory));

            stocktakeService.handleConfirmStocktake(2L);

            assertEquals(12, firstInventory.getQuantityOnHand());
            assertEquals(6, secondInventory.getQuantityOnHand());
            verify(transactionRepository, times(2)).save(any(InventoryTransaction.class));
            verify(lowStockAlertService).synchronizeForProduct(1L);
            verify(lowStockAlertService).synchronizeForProduct(2L);
        }
    }

    @Nested
    @DisplayName("Function26–30 · Tạo, sửa, hủy, truy vấn kiểm kê")
    @ExtendWith(MockitoExtension.class)
    class CrudAndQueryCases {
        @Mock
        private StocktakeRepository stocktakeRepository;

        @Mock
        private InventoryRepository inventoryRepository;

        @Mock
        private AuthorityService authorityService;

        @Mock
        private SecurityContext securityContext;

        @Mock
        private Authentication authentication;

        @InjectMocks
        private StocktakeService stocktakeService;

        private Stocktake mockStocktake;

        @BeforeEach
        void setUp() {
            mockStocktake = new Stocktake();
            mockStocktake.setId(1L);
            mockStocktake.setStatus(StocktakeStatusEnum.DRAFT);
            mockStocktake.setDetails(new ArrayList<>());
        }

        @Test
        @DisplayName("Function26 · UTCID03 – Mã phiếu đã tồn tại")
        void function26_utcid03_codeExistsThrowsException() {
            StocktakeDTO.CreateRequest request = new StocktakeDTO.CreateRequest("ST01", java.time.LocalDate.now(), "Note", List.of(new StocktakeDTO.DetailRequest(1L, 10, "Note")));
            when(stocktakeRepository.existsByStocktakeCode("ST01")).thenReturn(true);

            assertThrows(RuntimeException.class, () -> {
                stocktakeService.handleCreateStocktake(request);
            });
        }

        @Test
        @DisplayName("Function26 · UTCID04 – Mã phiếu hoặc ngày trống")
        void function26_utcid04_invalidInfoThrowsException() {
            StocktakeDTO.CreateRequest request = new StocktakeDTO.CreateRequest("", null, null, null);

            assertThrows(IllegalArgumentException.class, () -> {
                stocktakeService.handleCreateStocktake(request);
            });
        }

        @Test
        @DisplayName("Function27 · UTCID04 – Số lượng chi tiết khác danh sách gốc")
        void function27_utcid04_invalidDetailsSizeThrowsException() {
            mockStocktake.getDetails().add(new StocktakeDetail());
            when(stocktakeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(mockStocktake));

            StocktakeDTO.UpdateRequest request = new StocktakeDTO.UpdateRequest(1L, List.of());

            assertThrows(IllegalArgumentException.class, () -> {
                stocktakeService.handleUpdateDraft(request);
            });
        }

        @Test
        @DisplayName("Function27 · UTCID05 – Số lượng thực tế âm")
        void function27_utcid05_duplicateProductThrowsException() {
            Product p = new Product(); p.setId(1L);
            StocktakeDetail detail = new StocktakeDetail(); detail.setProduct(p); detail.setQuantitySystem(5);
            mockStocktake.getDetails().add(detail);

            when(stocktakeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(mockStocktake));

            StocktakeDTO.UpdateRequest request = new StocktakeDTO.UpdateRequest(1L, List.of(
                    new StocktakeDTO.CountUpdateRequest(1L, 10, ""),
                    new StocktakeDTO.CountUpdateRequest(1L, 12, "")
            ));

            assertThrows(IllegalArgumentException.class, () -> {
                stocktakeService.handleUpdateDraft(request);
            });
        }

        @Test
        @DisplayName("Function28 · UTCID01 – Hủy phiếu DRAFT")
        void function28_utcid01_success() {
            when(stocktakeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(mockStocktake));

            StocktakeDTO.Response response = stocktakeService.handleCancelStocktake(1L);

            assertEquals(StocktakeStatusEnum.CANCELLED, mockStocktake.getStatus());
            assertNotNull(response);
        }

        @Test
        @DisplayName("Function28 · UTCID02 – Hủy phiếu đã COMPLETED")
        void function28_utcid02_wrongStatusThrowsException() {
            mockStocktake.setStatus(StocktakeStatusEnum.COMPLETED);
            when(stocktakeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(mockStocktake));

            assertThrows(RuntimeException.class, () -> {
                stocktakeService.handleCancelStocktake(1L);
            });
        }

        @Test
        @DisplayName("Function29 · UTCID01 – Tìm phiếu tồn tại")
        void function29_utcid01_success() {
            when(stocktakeRepository.findWithDetailsById(1L)).thenReturn(Optional.of(mockStocktake));

            StocktakeDTO.Response response = stocktakeService.handleGetStocktakeById(1L);

            assertNotNull(response);
        }

        @Test
        @DisplayName("Function29 · UTCID02 – Không tìm thấy phiếu")
        void function29_utcid02_notFoundThrowsException() {
            when(stocktakeRepository.findWithDetailsById(99L)).thenReturn(Optional.empty());

            assertThrows(RuntimeException.class, () -> {
                stocktakeService.handleGetStocktakeById(99L);
            });
        }

        @Test
        @DisplayName("Function30 · UTCID01 – Không đặt bộ lọc trạng thái")
        void function30_utcid01_success() {
            Page<Stocktake> page = new PageImpl<>(List.of(mockStocktake));
            when(stocktakeRepository.findFiltered(any(), any())).thenReturn(page);

            var result = stocktakeService.handleGetAllStocktakes(1, 10, null);

            assertNotNull(result);
            assertEquals(1, result.getMeta().getTotal());
        }

        @Test
        @DisplayName("Function30 · Extra – Từ chối tham số phân trang không hợp lệ (current < 1, pageSize ngoài 1..100)")
        void function30_extra_invalidPaginationThrowsException() {
            assertThrows(IllegalArgumentException.class, () -> {
                stocktakeService.handleGetAllStocktakes(0, 10, null);
            });
        }
    }

    @Nested
    @DisplayName("Function26–30 · Bộ test bổ sung (Lab 4)")
    @ExtendWith(MockitoExtension.class)
    class AdditionalCases {
        private static final LocalDate COUNT_DATE = LocalDate.of(2026, 10, 20);

        @Mock private StocktakeRepository stocktakeRepository;
        @Mock private InventoryRepository inventoryRepository;
        @Mock private InventoryTransactionRepository transactionRepository;
        @Mock private LowStockAlertService lowStockAlertService;
        @Mock private AuthorityService authorityService;
        @InjectMocks private StocktakeService stocktakeService;

        private Stocktake draft;

        @BeforeEach
        void setUp() {
            draft = new Stocktake();
            draft.setId(10L);
            draft.setStocktakeCode("ST-010");
            draft.setStocktakeDate(COUNT_DATE);
            draft.setStatus(StocktakeStatusEnum.DRAFT);
            draft.setDetails(new ArrayList<>());
        }

        @AfterEach
        void clearSecurityContext() {
            SecurityContextHolder.clearContext();
        }

        private void authenticate() {
            SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("manager", "password"));
            when(authorityService.loadActive("manager"))
                .thenReturn(new AuthorityService.Snapshot(7L, "manager", "Manager", "encoded", null, Set.of(), Set.of()));
        }

        private Product product(long id, String code) {
            Product product = Product.builder().productCode(code).productName("Product " + id).unit("unit")
                .status(ProductStatusEnum.ACTIVE).minStockThreshold(3).build();
            product.setId(id);
            return product;
        }

        private Inventory inventory(Product product, int quantity) {
            Inventory inventory = Inventory.builder().product(product).quantityOnHand(quantity).build();
            inventory.setId(product.getId() + 100);
            return inventory;
        }

        private StocktakeDetail addDetail(Stocktake stocktake, Product product, int system, int actual) {
            StocktakeDetail detail = new StocktakeDetail();
            detail.setStocktake(stocktake);
            detail.setProduct(product);
            detail.setQuantitySystem(system);
            detail.setQuantityActual(actual);
            detail.setQuantityDifference(actual - system);
            stocktake.getDetails().add(detail);
            return detail;
        }

        private StocktakeDTO.CreateRequest createRequest(List<StocktakeDTO.DetailRequest> details) {
            return new StocktakeDTO.CreateRequest("ST-001", COUNT_DATE, "Kiểm kê tháng 10", details);
        }

        private void saveReturnsArgument() {
            when(stocktakeRepository.saveAndFlush(any(Stocktake.class))).thenAnswer(invocation -> invocation.getArgument(0));
        }

        private Stocktake stocktake(long id, StocktakeStatusEnum status) {
            Stocktake stocktake = new Stocktake();
            stocktake.setId(id);
            stocktake.setStocktakeCode("ST-" + id);
            stocktake.setStocktakeDate(COUNT_DATE);
            stocktake.setStatus(status);
            return stocktake;
        }

        @Test
        @DisplayName("Function26 · UTCID01 – Tạo phiếu kiểm kê hợp lệ")
        void function26_utcid01_createsDraftWithSnapshotAndPositiveDifference() {
            authenticate();
            Product spA = product(1L, "SP-A");
            when(inventoryRepository.findWithProductByProductId(1L)).thenReturn(Optional.of(inventory(spA, 10)));
            saveReturnsArgument();

            StocktakeDTO.Response response = stocktakeService.handleCreateStocktake(
                createRequest(List.of(new StocktakeDTO.DetailRequest(1L, 12, null))));

            assertEquals("ST-001", response.stocktakeCode());
            assertEquals(StocktakeStatusEnum.DRAFT, response.status());
            assertEquals(7L, response.createdBy());
            assertEquals(1, response.details().size());
            assertEquals(10, response.details().get(0).quantitySystem());
            assertEquals(12, response.details().get(0).quantityActual());
            assertEquals(2, response.details().get(0).quantityDifference());
        }

        @Test
        @DisplayName("Function26 · UTCID02 – Nhiều sản phẩm hợp lệ")
        void function26_utcid02_createsOneDetailPerProductWithOwnDifference() {
            authenticate();
            Product spA = product(1L, "SP-A");
            Product spB = product(2L, "SP-B");
            when(inventoryRepository.findWithProductByProductId(1L)).thenReturn(Optional.of(inventory(spA, 10)));
            when(inventoryRepository.findWithProductByProductId(2L)).thenReturn(Optional.of(inventory(spB, 4)));
            saveReturnsArgument();

            StocktakeDTO.Response response = stocktakeService.handleCreateStocktake(createRequest(List.of(
                new StocktakeDTO.DetailRequest(1L, 12, null),
                new StocktakeDTO.DetailRequest(2L, 0, null))));

            assertEquals(2, response.details().size());
            assertEquals("SP-A", response.details().get(0).productCode());
            assertEquals(2, response.details().get(0).quantityDifference());
            assertEquals("SP-B", response.details().get(1).productCode());
            assertEquals(-4, response.details().get(1).quantityDifference());
        }

        @Test
        @DisplayName("Function26 · UTCID05 – Danh sách chi tiết rỗng")
        void function26_utcid05_emptyDetailsAreRejected() {
            assertThrows(IllegalArgumentException.class, () -> stocktakeService.handleCreateStocktake(createRequest(List.of())));
            verify(stocktakeRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("Function26 · UTCID06 – Sản phẩm trùng trong chi tiết")
        void function26_utcid06_duplicateProductIsRejected() {
            authenticate();
            Product spA = product(1L, "SP-A");
            when(inventoryRepository.findWithProductByProductId(1L)).thenReturn(Optional.of(inventory(spA, 10)));

            assertThrows(IllegalArgumentException.class, () -> stocktakeService.handleCreateStocktake(createRequest(List.of(
                new StocktakeDTO.DetailRequest(1L, 12, null),
                new StocktakeDTO.DetailRequest(1L, 9, null)))));
            verify(stocktakeRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("Function26 · UTCID07 – Số lượng thực tế âm")
        void function26_utcid07_negativeActualQuantityIsRejected() {
            authenticate();

            assertThrows(IllegalArgumentException.class, () -> stocktakeService.handleCreateStocktake(
                createRequest(List.of(new StocktakeDTO.DetailRequest(1L, -1, null)))));
            verify(inventoryRepository, never()).findWithProductByProductId(any());
            verify(stocktakeRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("Function26 · UTCID08 – Sản phẩm không tồn tại")
        void function26_utcid08_unknownProductIsRejected() {
            authenticate();
            when(inventoryRepository.findWithProductByProductId(999L)).thenReturn(Optional.empty());

            assertThrows(IdInvalidException.class, () -> stocktakeService.handleCreateStocktake(
                createRequest(List.of(new StocktakeDTO.DetailRequest(999L, 5, null)))));
            verify(stocktakeRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("Function26 · UTCID09 – Tồn kho snapshot âm")
        void function26_utcid09_negativeSystemSnapshotIsRejected() {
            authenticate();
            Product spA = product(1L, "SP-A");
            when(inventoryRepository.findWithProductByProductId(1L)).thenReturn(Optional.of(inventory(spA, -1)));

            assertThrows(IllegalStateException.class, () -> stocktakeService.handleCreateStocktake(
                createRequest(List.of(new StocktakeDTO.DetailRequest(1L, 5, null)))));
            verify(stocktakeRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("Function27 · UTCID01 – Cập nhật số lượng thực tế hợp lệ")
        void function27_utcid01_updatesActualAndRecalculatesDifference() {
            StocktakeDetail detail = addDetail(draft, product(1L, "SP-A"), 10, 10);
            when(stocktakeRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(draft));

            StocktakeDTO.Response response = stocktakeService.handleUpdateDraft(new StocktakeDTO.UpdateRequest(10L,
                List.of(new StocktakeDTO.CountUpdateRequest(1L, 13, "đếm lại"))));

            assertEquals(13, detail.getQuantityActual());
            assertEquals(3, detail.getQuantityDifference());
            assertEquals("đếm lại", detail.getNote());
            assertEquals(3, response.details().get(0).quantityDifference());
        }

        @Test
        @DisplayName("Function27 · UTCID02 – Số thực tế bằng 0")
        void function27_utcid02_zeroActualQuantityIsAccepted() {
            StocktakeDetail detail = addDetail(draft, product(1L, "SP-A"), 10, 10);
            when(stocktakeRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(draft));

            stocktakeService.handleUpdateDraft(new StocktakeDTO.UpdateRequest(10L,
                List.of(new StocktakeDTO.CountUpdateRequest(1L, 0, null))));

            assertEquals(0, detail.getQuantityActual());
            assertEquals(-10, detail.getQuantityDifference());
        }

        @Test
        @DisplayName("Function27 · UTCID03 – Phiếu không ở DRAFT")
        void function27_utcid03_nonDraftStocktakeIsRejectedAndUnchanged() {
            draft.setStatus(StocktakeStatusEnum.COMPLETED);
            StocktakeDetail detail = addDetail(draft, product(1L, "SP-A"), 10, 10);
            when(stocktakeRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(draft));

            assertThrows(IllegalStateException.class, () -> stocktakeService.handleUpdateDraft(new StocktakeDTO.UpdateRequest(10L,
                List.of(new StocktakeDTO.CountUpdateRequest(1L, 13, null)))));
            assertEquals(10, detail.getQuantityActual());
            assertEquals(0, detail.getQuantityDifference());
        }

        @Test
        @DisplayName("Function27 · UTCID04 – Số lượng chi tiết khác danh sách gốc")
        void function27_utcid04_productNotInOriginalStocktakeIsRejected() {
            StocktakeDetail detail = addDetail(draft, product(1L, "SP-A"), 10, 10);
            when(stocktakeRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(draft));

            assertThrows(IdInvalidException.class, () -> stocktakeService.handleUpdateDraft(new StocktakeDTO.UpdateRequest(10L,
                List.of(new StocktakeDTO.CountUpdateRequest(2L, 13, null)))));
            assertEquals(10, detail.getQuantityActual());
        }

        @Test
        @DisplayName("Function27 · UTCID05 – Số lượng thực tế âm")
        void function27_utcid05_negativeActualQuantityIsRejected() {
            StocktakeDetail detail = addDetail(draft, product(1L, "SP-A"), 10, 10);
            when(stocktakeRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(draft));

            assertThrows(IllegalArgumentException.class, () -> stocktakeService.handleUpdateDraft(new StocktakeDTO.UpdateRequest(10L,
                List.of(new StocktakeDTO.CountUpdateRequest(1L, -1, null)))));
            assertEquals(10, detail.getQuantityActual());
        }

        @Test
        @DisplayName("Function27 · UTCID06 – Phiếu không tồn tại")
        void function27_utcid06_missingStocktakeThrows() {
            when(stocktakeRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

            assertThrows(IdInvalidException.class, () -> stocktakeService.handleUpdateDraft(new StocktakeDTO.UpdateRequest(999L,
                List.of(new StocktakeDTO.CountUpdateRequest(1L, 1, null)))));
        }

        @Test
        @DisplayName("Function28 · UTCID03 – Phiếu không tồn tại")
        void function28_utcid03_missingStocktakeThrows() {
            when(stocktakeRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

            assertThrows(IdInvalidException.class, () -> stocktakeService.handleCancelStocktake(999L));
        }

        @Test
        @DisplayName("Function28 · UTCID04 – Hủy phiếu đã CANCELLED")
        void function28_utcid04_alreadyCancelledStocktakeIsRejected() {
            draft.setStatus(StocktakeStatusEnum.CANCELLED);
            when(stocktakeRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(draft));

            assertThrows(IllegalStateException.class, () -> stocktakeService.handleCancelStocktake(10L));
            assertEquals(StocktakeStatusEnum.CANCELLED, draft.getStatus());
        }

        @Test
        @DisplayName("Function29 · UTCID03 – ID null")
        void function29_utcid03_nullIdIsRejected() {
            when(stocktakeRepository.findWithDetailsById(isNull())).thenReturn(Optional.empty());

            assertThrows(IdInvalidException.class, () -> stocktakeService.handleGetStocktakeById(null));
        }

        @Test
        @DisplayName("Function30 · UTCID02 – Lọc phiếu DRAFT")
        void function30_utcid02_filtersDraftStocktakesSortedByIdDescending() {
            when(stocktakeRepository.findFiltered(eq(StocktakeStatusEnum.DRAFT), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(stocktake(2L, StocktakeStatusEnum.DRAFT), stocktake(1L, StocktakeStatusEnum.DRAFT))));

            var result = stocktakeService.handleGetAllStocktakes(1, 10, StocktakeStatusEnum.DRAFT);

            ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
            verify(stocktakeRepository).findFiltered(eq(StocktakeStatusEnum.DRAFT), pageable.capture());
            assertEquals(Sort.Direction.DESC, pageable.getValue().getSort().getOrderFor("id").getDirection());
            assertEquals(2, result.getResult().size());
            assertTrue(result.getResult().stream().allMatch(s -> s.status() == StocktakeStatusEnum.DRAFT));
        }

        @Test
        @DisplayName("Function30 · UTCID03 – Lọc phiếu COMPLETED")
        void function30_utcid03_filtersCompletedStocktakes() {
            when(stocktakeRepository.findFiltered(eq(StocktakeStatusEnum.COMPLETED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(stocktake(3L, StocktakeStatusEnum.COMPLETED))));

            var result = stocktakeService.handleGetAllStocktakes(1, 10, StocktakeStatusEnum.COMPLETED);

            assertEquals(StocktakeStatusEnum.COMPLETED, result.getResult().get(0).status());
        }

        @Test
        @DisplayName("Function30 · UTCID04 – Lọc phiếu CANCELLED")
        void function30_utcid04_filtersCancelledStocktakes() {
            when(stocktakeRepository.findFiltered(eq(StocktakeStatusEnum.CANCELLED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(stocktake(4L, StocktakeStatusEnum.CANCELLED))));

            var result = stocktakeService.handleGetAllStocktakes(1, 10, StocktakeStatusEnum.CANCELLED);

            assertEquals(StocktakeStatusEnum.CANCELLED, result.getResult().get(0).status());
        }

        @Test
        @DisplayName("Function30 · UTCID05 – Không có phiếu theo trạng thái DRAFT")
        void function30_utcid05_noDraftStocktakesReturnsEmptyPage() {
            when(stocktakeRepository.findFiltered(eq(StocktakeStatusEnum.DRAFT), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

            var result = stocktakeService.handleGetAllStocktakes(1, 10, StocktakeStatusEnum.DRAFT);

            assertTrue(result.getResult().isEmpty());
            assertEquals(0, result.getMeta().getTotal());
        }

        @Test
        @DisplayName("Function30 · UTCID06 – Không có phiếu kiểm kê")
        void function30_utcid06_noStocktakesAtAllReturnsEmptyPage() {
            when(stocktakeRepository.findFiltered(isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

            var result = stocktakeService.handleGetAllStocktakes(1, 10, null);

            assertTrue(result.getResult().isEmpty());
            assertEquals(0, result.getMeta().getTotal());
        }
    }

    @Nested
    @DisplayName("Function31 · Lịch sử giao dịch điều chỉnh")
    @ExtendWith(MockitoExtension.class)
    class TransactionCases {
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
        @DisplayName("Function31 · UTCID01 – Có giao dịch điều chỉnh")
        void function31_utcid01_returnsMappedTransactionsWhenStocktakeAndHistoryExist() {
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
        @DisplayName("Function31 · UTCID02 – Không có giao dịch")
        void function31_utcid02_returnsEmptyListWhenStocktakeHasNoTransactions() {
            when(stocktakeRepository.existsById(10L)).thenReturn(true);
            when(transactionRepository.findByStocktakeId(10L)).thenReturn(List.of());
            assertTrue(stocktakeService.handleGetTransactions(10L).isEmpty());
        }

        @Test
        @DisplayName("Function31 · UTCID03 – ID không hợp lệ")
        void function31_utcid03_rejectsUnknownStocktake() {
            when(stocktakeRepository.existsById(99L)).thenReturn(false);
            assertThrows(IdInvalidException.class, () -> stocktakeService.handleGetTransactions(99L));
            verify(transactionRepository, never()).findByStocktakeId(any());
        }
    }
}
