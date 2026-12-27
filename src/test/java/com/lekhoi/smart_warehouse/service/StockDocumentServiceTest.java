package com.lekhoi.smart_warehouse.service;

import com.lekhoi.smart_warehouse.domain.dto.StockDocumentDTO;
import com.lekhoi.smart_warehouse.domain.entity.Inventory;
import com.lekhoi.smart_warehouse.domain.entity.InventoryTransaction;
import com.lekhoi.smart_warehouse.domain.entity.Product;
import com.lekhoi.smart_warehouse.domain.entity.StockDocument;
import com.lekhoi.smart_warehouse.domain.entity.StockDocumentDetail;
import com.lekhoi.smart_warehouse.domain.entity.Supplier;
import com.lekhoi.smart_warehouse.repository.InventoryRepository;
import com.lekhoi.smart_warehouse.repository.InventoryTransactionRepository;
import com.lekhoi.smart_warehouse.repository.ProductRepository;
import com.lekhoi.smart_warehouse.repository.StockDocumentRepository;
import com.lekhoi.smart_warehouse.repository.SupplierRepository;
import com.lekhoi.smart_warehouse.service.AuthorityService;
import com.lekhoi.smart_warehouse.service.LowStockAlertService;
import com.lekhoi.smart_warehouse.service.StockDocumentService;
import com.lekhoi.smart_warehouse.util.constant.InventoryTransactionTypeEnum;
import com.lekhoi.smart_warehouse.util.constant.ProductStatusEnum;
import com.lekhoi.smart_warehouse.util.constant.StockDocumentStatusEnum;
import com.lekhoi.smart_warehouse.util.constant.StockDocumentTypeEnum;
import com.lekhoi.smart_warehouse.util.constant.SupplierStatusEnum;
import com.lekhoi.smart_warehouse.util.error.ExceptionCustom.AlreadyExistsException;
import com.lekhoi.smart_warehouse.util.error.ExceptionCustom.IdInvalidException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.when;

/**
 * Unit test cho StockDocumentService – Function01, Function18–25 (Lab 2 / Lab 3, SE113).
 * Quy ước tên: functionXX_utcidYY_moTa → sheet FunctionXX, cột UTCIDYY trong Lab2_Final.xlsx;
 * functionXX_extra_moTa là test bổ sung không thuộc UTC nào.
 */
@DisplayName("StockDocumentService – Function01, Function18–25")
class StockDocumentServiceTest {

    @Nested
    @DisplayName("Function01, Function18–20 · Xác nhận, tạo, sửa nháp, gửi phiếu")
    @ExtendWith(MockitoExtension.class)
    class ConfirmCreateUpdateSubmitCases {
        @Mock private StockDocumentRepository documentRepository;
        @Mock private InventoryTransactionRepository transactionRepository;
        @Mock private InventoryRepository inventoryRepository;
        @Mock private ProductRepository productRepository;
        @Mock private SupplierRepository supplierRepository;
        @Mock private LowStockAlertService lowStockAlertService;
        @Mock private AuthorityService authorityService;
        @InjectMocks private StockDocumentService stockDocumentService;

        private Product activeProduct() {
            Product product = Product.builder().productCode("P-1").productName("Rice").unit("bag")
                .status(ProductStatusEnum.ACTIVE).minStockThreshold(3).build();
            product.setId(1L);
            return product;
        }

        private Supplier supplier(SupplierStatusEnum status) {
            Supplier supplier = Supplier.builder().supplierCode("S-1").supplierName("Supplier")
                .status(status).build();
            supplier.setId(2L);
            return supplier;
        }

        private StockDocumentDTO.DetailRequest detail(Long productId, Integer quantity) {
            return new StockDocumentDTO.DetailRequest(productId, quantity);
        }

        private StockDocumentDTO.CreateRequest createRequest(StockDocumentTypeEnum type, Long supplierId,
                List<StockDocumentDTO.DetailRequest> details) {
            return new StockDocumentDTO.CreateRequest(" DOC-1 ", type, supplierId,
                LocalDate.of(2025, 1, 5), "note", details);
        }

        private void authenticate() {
            SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("operator", "password"));
            when(authorityService.loadActive("operator"))
                .thenReturn(new AuthorityService.Snapshot(7L, "operator", "Operator", "encoded", null, java.util.Set.of(), java.util.Set.of()));
        }

        @AfterEach
        void clearSecurityContext() {
            SecurityContextHolder.clearContext();
        }

        private Product product(long id, ProductStatusEnum status, int threshold) {
            Product product = Product.builder().productCode("P-" + id).productName("Product " + id)
                .unit("unit").status(status).minStockThreshold(threshold).build();
            product.setId(id);
            return product;
        }

        private Inventory inventory(Product product, int quantity) {
            return Inventory.builder().product(product).quantityOnHand(quantity).build();
        }

        private StockDocument pendingDocument(StockDocumentTypeEnum type, SupplierStatusEnum supplierStatus,
                Product... products) {
            StockDocument document = new StockDocument();
            document.setId(1L);
            document.setDocumentCode("DOC-1");
            document.setDocumentType(type);
            document.setDocumentDate(LocalDate.of(2025, 1, 1));
            document.setCreatedBy(7L);
            document.setStatus(StockDocumentStatusEnum.PENDING_CHECK);
            if (supplierStatus != null) {
                Supplier supplier = new Supplier();
                supplier.setId(5L);
                supplier.setSupplierCode("SUP-1");
                supplier.setStatus(supplierStatus);
                document.setSupplier(supplier);
            }
            for (Product item : products) {
                StockDocumentDetail detail = new StockDocumentDetail();
                detail.setDocument(document);
                detail.setProduct(item);
                detail.setQuantity(2);
                document.getDetails().add(detail);
            }
            return document;
        }

        private void stubPendingDocument(StockDocument document) {
            when(documentRepository.findByIdForUpdate(document.getId())).thenReturn(Optional.of(document));
        }

        private StockDocument existingDraft() {
            StockDocument document = new StockDocument(); document.setId(10L); document.setDocumentCode("OLD");
            document.setDocumentType(StockDocumentTypeEnum.EXPORT); document.setDocumentDate(LocalDate.of(2025, 1, 1));
            document.setStatus(StockDocumentStatusEnum.DRAFT); document.setDetails(new java.util.ArrayList<>());
            return document;
        }

        private void stubExisting(StockDocument document) {
            when(documentRepository.findByIdForUpdate(document.getId())).thenReturn(Optional.of(document));
        }

        private StockDocumentDTO.UpdateRequest updateRequest(Long id, String code, List<StockDocumentDTO.DetailRequest> details) {
            return new StockDocumentDTO.UpdateRequest(id, code, StockDocumentTypeEnum.EXPORT, null, LocalDate.of(2025, 2, 1), "updated", details);
        }

        @Test
        @DisplayName("Function01 · UTCID01 – Nhập kho một dòng hợp lệ")
        void function01_utcid01_import_updatesInventoryTransactionAndAlert() {
            Product p = product(1, ProductStatusEnum.ACTIVE, 5);
            StockDocument document = pendingDocument(StockDocumentTypeEnum.IMPORT, SupplierStatusEnum.ACTIVE, p);
            document.getDetails().get(0).setQuantity(5);
            Inventory stock = inventory(p, 10);
            stubPendingDocument(document);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(stock));

            var response = stockDocumentService.handleConfirmDocument(1L);

            ArgumentCaptor<InventoryTransaction> captor = ArgumentCaptor.forClass(InventoryTransaction.class);
            verify(transactionRepository).save(captor.capture());
            InventoryTransaction transaction = captor.getValue();
            assertEquals(15, stock.getQuantityOnHand());
            assertEquals(InventoryTransactionTypeEnum.IMPORT, transaction.getTransactionType());
            assertEquals(10, transaction.getQuantityBefore());
            assertEquals(15, transaction.getQuantityAfter());
            assertEquals(5, transaction.getQuantityChange());
            assertEquals(StockDocumentStatusEnum.COMPLETED, document.getStatus());
            assertEquals(StockDocumentStatusEnum.COMPLETED, response.status());
            verify(lowStockAlertService).synchronizeForProduct(1L);
        }

        @Test
        @DisplayName("Function01 · UTCID02 – Xuất kho nhỏ hơn tồn")
        void function01_utcid02_export_updatesInventoryAndRecordsNegativeChange() {
            Product p = product(1, ProductStatusEnum.ACTIVE, 5);
            StockDocument document = pendingDocument(StockDocumentTypeEnum.EXPORT, null, p);
            document.getDetails().get(0).setQuantity(4);
            Inventory stock = inventory(p, 10);
            stubPendingDocument(document);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(stock));

            stockDocumentService.handleConfirmDocument(1L);

            ArgumentCaptor<InventoryTransaction> captor = ArgumentCaptor.forClass(InventoryTransaction.class);
            verify(transactionRepository).save(captor.capture());
            assertEquals(6, stock.getQuantityOnHand());
            assertEquals(InventoryTransactionTypeEnum.EXPORT, captor.getValue().getTransactionType());
            assertEquals(-4, captor.getValue().getQuantityChange());
        }

        @Test
        @DisplayName("Function01 · UTCID03 – Xuất đúng bằng tồn")
        void function01_utcid03_exportExactlyAllStockLeavesZero() {
            Product p = product(1, ProductStatusEnum.ACTIVE, 0);
            StockDocument document = pendingDocument(StockDocumentTypeEnum.EXPORT, null, p);
            document.getDetails().get(0).setQuantity(10);
            Inventory stock = inventory(p, 10);
            stubPendingDocument(document);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(stock));
            stockDocumentService.handleConfirmDocument(1L);
            assertEquals(0, stock.getQuantityOnHand());
        }

        @Test
        @DisplayName("Function01 · UTCID04 – Không tìm thấy phiếu")
        void function01_utcid04_missingDocumentDoesNotReadInventoryOrSaveTransaction() {
            when(documentRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> stockDocumentService.handleConfirmDocument(99L));
            verifyNoInteractions(inventoryRepository, transactionRepository);
        }

        @Test
        @DisplayName("Function01 · UTCID05 – Phiếu sai trạng thái")
        void function01_utcid05_wrongStatusIsRejected() {
            StockDocument document = pendingDocument(StockDocumentTypeEnum.EXPORT, null, product(1, ProductStatusEnum.ACTIVE, 1));
            document.setStatus(StockDocumentStatusEnum.DRAFT);
            stubPendingDocument(document);
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleConfirmDocument(1L));
            verifyNoInteractions(inventoryRepository, transactionRepository);
        }

        @Test
        @DisplayName("Function01 · UTCID06 – Phiếu không có chi tiết")
        void function01_utcid06_emptyDetailsIsRejected() {
            StockDocument document = pendingDocument(StockDocumentTypeEnum.EXPORT, null);
            stubPendingDocument(document);
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleConfirmDocument(1L));
            verifyNoInteractions(inventoryRepository, transactionRepository);
        }

        @Test
        @DisplayName("Function01 · UTCID07 – Không tìm thấy Inventory")
        void function01_utcid07_missingInventoryIsRejectedBeforeSavingTransaction() {
            StockDocument document = pendingDocument(StockDocumentTypeEnum.EXPORT, null, product(1, ProductStatusEnum.ACTIVE, 1));
            stubPendingDocument(document);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> stockDocumentService.handleConfirmDocument(1L));
            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Function01 · UTCID08 – Tồn kho hiện tại âm")
        void function01_utcid08_negativeCurrentInventoryIsRejected() {
            Product p = product(1, ProductStatusEnum.ACTIVE, 1);
            StockDocument document = pendingDocument(StockDocumentTypeEnum.IMPORT, SupplierStatusEnum.ACTIVE, p);
            stubPendingDocument(document);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory(p, -1)));
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleConfirmDocument(1L));
            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Function01 · UTCID09 – Xuất vượt tồn")
        void function01_utcid09_exportGreaterThanStockIsRejected() {
            Product p = product(1, ProductStatusEnum.ACTIVE, 1);
            StockDocument document = pendingDocument(StockDocumentTypeEnum.EXPORT, null, p);
            document.getDetails().get(0).setQuantity(5);
            stubPendingDocument(document);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory(p, 4)));
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleConfirmDocument(1L));
            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Function01 · UTCID10 – Import làm tràn số nguyên")
        void function01_utcid10_importOverflowIsRejected() {
            Product p = product(1, ProductStatusEnum.ACTIVE, 1);
            StockDocument document = pendingDocument(StockDocumentTypeEnum.IMPORT, SupplierStatusEnum.ACTIVE, p);
            document.getDetails().get(0).setQuantity(1);
            stubPendingDocument(document);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(inventory(p, Integer.MAX_VALUE)));
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleConfirmDocument(1L));
            verify(transactionRepository, never()).save(any());
        }

        @Test
        @DisplayName("Function01 · UTCID11 – Hai dòng trùng sản phẩm")
        void function01_utcid11_duplicateProductIsRejected() {
            Product p = product(1, ProductStatusEnum.ACTIVE, 1);
            StockDocument document = pendingDocument(StockDocumentTypeEnum.EXPORT, null, p, p);
            stubPendingDocument(document);
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleConfirmDocument(1L));
            verifyNoInteractions(inventoryRepository, transactionRepository);
        }

        @Test
        @DisplayName("Function01 · UTCID12 – Nhà cung cấp nhập kho không ACTIVE")
        void function01_utcid12_importWithInactiveSupplierIsRejected() {
            Product p = product(1, ProductStatusEnum.ACTIVE, 1);
            StockDocument document = pendingDocument(StockDocumentTypeEnum.IMPORT, SupplierStatusEnum.INACTIVE, p);
            stubPendingDocument(document);
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleConfirmDocument(1L));
            verifyNoInteractions(inventoryRepository, transactionRepository);
        }

        @Test
        @DisplayName("Function01 · UTCID13 – Sản phẩm không ACTIVE")
        void function01_utcid13_inactiveProductIsRejected() {
            Product p = product(1, ProductStatusEnum.INACTIVE, 1);
            StockDocument document = pendingDocument(StockDocumentTypeEnum.EXPORT, null, p);
            stubPendingDocument(document);
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleConfirmDocument(1L));
            verifyNoInteractions(inventoryRepository, transactionRepository);
        }

        @Test
        @DisplayName("Function01 · UTCID14 – Số lượng chi tiết bằng 0")
        void function01_utcid14_zeroQuantityIsRejected() {
            Product p = product(1, ProductStatusEnum.ACTIVE, 1);
            StockDocument document = pendingDocument(StockDocumentTypeEnum.EXPORT, null, p);
            document.getDetails().get(0).setQuantity(0);
            stubPendingDocument(document);
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleConfirmDocument(1L));
            verifyNoInteractions(inventoryRepository, transactionRepository);
        }

        @Test
        @DisplayName("Function01 · UTCID15 – Nhiều dòng sản phẩm hợp lệ")
        void function01_utcid15_multipleValidProductsUpdatesBothAndSynchronizesAlerts() {
            Product first = product(1, ProductStatusEnum.ACTIVE, 1);
            Product second = product(2, ProductStatusEnum.ACTIVE, 1);
            StockDocument document = pendingDocument(StockDocumentTypeEnum.IMPORT, SupplierStatusEnum.ACTIVE, first, second);
            stubPendingDocument(document);
            Inventory stock1 = inventory(first, 3);
            Inventory stock2 = inventory(second, 7);
            when(inventoryRepository.findByProductIdForUpdate(1L)).thenReturn(Optional.of(stock1));
            when(inventoryRepository.findByProductIdForUpdate(2L)).thenReturn(Optional.of(stock2));

            stockDocumentService.handleConfirmDocument(1L);

            assertEquals(5, stock1.getQuantityOnHand());
            assertEquals(9, stock2.getQuantityOnHand());
            verify(transactionRepository, times(2)).save(any(InventoryTransaction.class));
            verify(lowStockAlertService).synchronizeForProduct(1L);
            verify(lowStockAlertService).synchronizeForProduct(2L);
        }

        @Test
        @DisplayName("Function18 · UTCID01 – Tạo phiếu IMPORT hợp lệ")
        void function18_utcid01_importCreatesDraftWithSupplierAndDetails() {
            authenticate(); Product product = activeProduct(); Supplier supplier = supplier(SupplierStatusEnum.ACTIVE);
            when(documentRepository.existsByDocumentCode("DOC-1")).thenReturn(false);
            when(supplierRepository.findById(2L)).thenReturn(Optional.of(supplier));
            when(productRepository.findById(1L)).thenReturn(Optional.of(product));
            when(documentRepository.saveAndFlush(any(StockDocument.class))).thenAnswer(invocation -> invocation.getArgument(0));

            var response = stockDocumentService.handleCreateDocument(createRequest(StockDocumentTypeEnum.IMPORT, 2L, List.of(detail(1L, 5))));

            assertEquals("DOC-1", response.documentCode()); assertEquals(StockDocumentStatusEnum.DRAFT, response.status());
            assertEquals(7L, response.createdBy()); assertEquals(2L, response.supplierId());
            assertEquals(1, response.details().size()); assertEquals(5, response.details().get(0).quantity());
        }

        @Test
        @DisplayName("Function18 · UTCID02 – Tạo phiếu EXPORT hợp lệ không supplier")
        void function18_utcid02_exportWithoutSupplierIsAllowed() {
            authenticate(); Product product = activeProduct();
            when(documentRepository.existsByDocumentCode("DOC-1")).thenReturn(false);
            when(productRepository.findById(1L)).thenReturn(Optional.of(product));
            when(documentRepository.saveAndFlush(any(StockDocument.class))).thenAnswer(invocation -> invocation.getArgument(0));
            var response = stockDocumentService.handleCreateDocument(createRequest(StockDocumentTypeEnum.EXPORT, null, List.of(detail(1L, 2))));
            assertEquals(StockDocumentTypeEnum.EXPORT, response.documentType()); assertNull(response.supplierId());
            assertEquals(StockDocumentStatusEnum.DRAFT, response.status());
        }

        @Test
        @DisplayName("Function18 · UTCID03 – Mã phiếu bị trùng")
        void function18_utcid03_duplicateCodeRejectedBeforeSave() {
            when(documentRepository.existsByDocumentCode("DOC-1")).thenReturn(true);
            assertThrows(AlreadyExistsException.class, () -> stockDocumentService.handleCreateDocument(createRequest(StockDocumentTypeEnum.EXPORT, null, List.of(detail(1L, 1)))));
            verify(documentRepository, never()).saveAndFlush(any()); verifyNoInteractions(productRepository, supplierRepository);
        }

        @Test
        @DisplayName("Function18 · UTCID04 – IMPORT không có supplierId")
        void function18_utcid04_importRequiresSupplier() {
            authenticate(); when(documentRepository.existsByDocumentCode("DOC-1")).thenReturn(false);
            assertThrows(IllegalArgumentException.class, () -> stockDocumentService.handleCreateDocument(createRequest(StockDocumentTypeEnum.IMPORT, null, List.of(detail(1L, 1)))));
            verify(documentRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("Function18 · UTCID05 – Supplier không tồn tại hoặc không ACTIVE")
        void function18_utcid05_missingOrInactiveSupplierRejected() {
            authenticate(); when(documentRepository.existsByDocumentCode("DOC-1")).thenReturn(false);
            when(supplierRepository.findById(2L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> stockDocumentService.handleCreateDocument(createRequest(StockDocumentTypeEnum.IMPORT, 2L, List.of(detail(1L, 1)))));
            when(supplierRepository.findById(2L)).thenReturn(Optional.of(supplier(SupplierStatusEnum.INACTIVE)));
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleCreateDocument(createRequest(StockDocumentTypeEnum.IMPORT, 2L, List.of(detail(1L, 1)))));
            verify(documentRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("Function18 · UTCID06 – Export có supplierId")
        void function18_utcid06_exportMustNotHaveSupplier() {
            authenticate(); when(documentRepository.existsByDocumentCode("DOC-1")).thenReturn(false);
            assertThrows(IllegalArgumentException.class, () -> stockDocumentService.handleCreateDocument(createRequest(StockDocumentTypeEnum.EXPORT, 2L, List.of(detail(1L, 1)))));
            verifyNoInteractions(supplierRepository);
        }

        @Test
        @DisplayName("Function18 · UTCID07 – Details rỗng hoặc quantity <=0")
        void function18_utcid07_rejectsEmptyDetailsAndInvalidQuantity() {
            authenticate(); when(documentRepository.existsByDocumentCode("DOC-1")).thenReturn(false);
            assertThrows(IllegalArgumentException.class, () -> stockDocumentService.handleCreateDocument(createRequest(StockDocumentTypeEnum.EXPORT, null, List.of())));
            assertThrows(IllegalArgumentException.class, () -> stockDocumentService.handleCreateDocument(createRequest(StockDocumentTypeEnum.EXPORT, null, List.of(detail(1L, 0)))));
            verify(documentRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("Function18 · UTCID08 – Product không tồn tại hoặc không ACTIVE")
        void function18_utcid08_rejectsMissingOrInactiveProduct() {
            authenticate(); when(documentRepository.existsByDocumentCode("DOC-1")).thenReturn(false);
            when(productRepository.findById(1L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> stockDocumentService.handleCreateDocument(createRequest(StockDocumentTypeEnum.EXPORT, null, List.of(detail(1L, 1)))));
            Product inactive = activeProduct(); inactive.setStatus(ProductStatusEnum.INACTIVE);
            when(productRepository.findById(1L)).thenReturn(Optional.of(inactive));
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleCreateDocument(createRequest(StockDocumentTypeEnum.EXPORT, null, List.of(detail(1L, 1)))));
            verify(documentRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("Function18 · UTCID09 – Trùng sản phẩm trong cùng phiếu")
        void function18_utcid09_duplicateProductRejected() {
            authenticate(); when(documentRepository.existsByDocumentCode("DOC-1")).thenReturn(false);
            when(productRepository.findById(1L)).thenReturn(Optional.of(activeProduct()));
            assertThrows(IllegalArgumentException.class, () -> stockDocumentService.handleCreateDocument(createRequest(StockDocumentTypeEnum.EXPORT, null, List.of(detail(1L, 1), detail(1L, 2)))));
            verify(documentRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("Function19 · UTCID01 – Cập nhật nháp hợp lệ")
        void function19_utcid01_updatesDraftAndReplacesDetails() {
            StockDocument document = existingDraft(); stubExisting(document); Product product = activeProduct();
            when(documentRepository.existsByDocumentCodeAndIdNot("NEW", 10L)).thenReturn(false);
            when(productRepository.findById(1L)).thenReturn(Optional.of(product));
            var response = stockDocumentService.handleUpdateDraft(updateRequest(10L, " NEW ", List.of(detail(1L, 4))));
            assertEquals("NEW", document.getDocumentCode()); assertEquals(StockDocumentStatusEnum.DRAFT, response.status());
            assertEquals(1, document.getDetails().size()); assertEquals(4, document.getDetails().get(0).getQuantity());
            verify(documentRepository).flush();
        }

        @Test
        @DisplayName("Function19 · UTCID02 – Không tìm thấy phiếu")
        void function19_utcid02_missingDocumentThrows() {
            when(documentRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> stockDocumentService.handleUpdateDraft(updateRequest(99L, "NEW", List.of(detail(1L, 1)))));
        }

        @Test
        @DisplayName("Function19 · UTCID03 – Phiếu không ở DRAFT")
        void function19_utcid03_nonDraftDocumentThrows() {
            StockDocument document = existingDraft(); document.setStatus(StockDocumentStatusEnum.COMPLETED); stubExisting(document);
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleUpdateDraft(updateRequest(10L, "NEW", List.of(detail(1L, 1)))));
        }

        @Test
        @DisplayName("Function19 · UTCID04 – Mã phiếu trùng mã bản ghi khác")
        void function19_utcid04_duplicateCodeThrows() {
            StockDocument document = existingDraft(); stubExisting(document);
            when(documentRepository.existsByDocumentCodeAndIdNot("NEW", 10L)).thenReturn(true);
            assertThrows(AlreadyExistsException.class, () -> stockDocumentService.handleUpdateDraft(updateRequest(10L, "NEW", List.of(detail(1L, 1)))));
            verify(documentRepository, never()).flush();
        }

        @Test
        @DisplayName("Function19 · UTCID05 – Danh sách chi tiết rỗng")
        void function19_utcid05_invalidDetailsRejectedWithoutMutation() {
            StockDocument document = existingDraft(); stubExisting(document);
            assertThrows(IllegalArgumentException.class, () -> stockDocumentService.handleUpdateDraft(updateRequest(10L, "NEW", List.of())));
            assertThrows(IllegalArgumentException.class, () -> stockDocumentService.handleUpdateDraft(updateRequest(10L, "NEW", List.of(detail(1L, 0)))));
            assertEquals("OLD", document.getDocumentCode());
        }

        @Test
        @DisplayName("Function19 · UTCID06 – Sản phẩm trùng hoặc quantity không hợp lệ")
        void function19_utcid06_duplicateProductRejected() {
            StockDocument document = existingDraft(); stubExisting(document); Product product = activeProduct();
            when(productRepository.findById(1L)).thenReturn(Optional.of(product));
            assertThrows(IllegalArgumentException.class, () -> stockDocumentService.handleUpdateDraft(updateRequest(10L, "NEW", List.of(detail(1L, 1), detail(1L, 2)))));
        }

        @Test
        @DisplayName("Function19 · UTCID06 – Sản phẩm trùng hoặc quantity không hợp lệ")
        void function19_utcid06_missingOrInactiveProductRejected() {
            StockDocument document = existingDraft(); stubExisting(document); when(documentRepository.existsByDocumentCodeAndIdNot("NEW", 10L)).thenReturn(false);
            when(productRepository.findById(1L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> stockDocumentService.handleUpdateDraft(updateRequest(10L, "NEW", List.of(detail(1L, 1)))));
            Product inactive = activeProduct(); inactive.setStatus(ProductStatusEnum.INACTIVE);
            when(productRepository.findById(1L)).thenReturn(Optional.of(inactive));
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleUpdateDraft(updateRequest(10L, "NEW", List.of(detail(1L, 1)))));
        }

        @Test
        @DisplayName("Function20 · UTCID01 – Submit phiếu hợp lệ")
        void function20_utcid01_validDraftMovesToPendingCheck() {
            StockDocument document = existingDraft(); Product product = activeProduct();
            com.lekhoi.smart_warehouse.domain.entity.StockDocumentDetail detail = new com.lekhoi.smart_warehouse.domain.entity.StockDocumentDetail();
            detail.setDocument(document); detail.setProduct(product); detail.setQuantity(3); document.getDetails().add(detail); stubExisting(document);
            var response = stockDocumentService.handleSubmitDocument(10L);
            assertEquals(StockDocumentStatusEnum.PENDING_CHECK, document.getStatus()); assertEquals(StockDocumentStatusEnum.PENDING_CHECK, response.status());
        }

        @Test
        @DisplayName("Function20 · UTCID02, UTCID03 – Phiếu không tồn tại / Phiếu đã ở PENDING_CHECK/COMPLETED")
        void function20_utcid02_03_missingOrWrongStatusRejected() {
            when(documentRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> stockDocumentService.handleSubmitDocument(99L));
            StockDocument document = existingDraft(); document.setStatus(StockDocumentStatusEnum.COMPLETED); stubExisting(document);
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleSubmitDocument(10L));
        }

        @Test
        @DisplayName("Function20 · UTCID04 – Dữ liệu chi tiết/supplier/product không hợp lệ")
        void function20_utcid04_emptyDetailsRejected() {
            StockDocument document = existingDraft(); stubExisting(document);
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleSubmitDocument(10L));
            assertEquals(StockDocumentStatusEnum.DRAFT, document.getStatus());
        }

        @Test
        @DisplayName("Function20 · UTCID04 – Dữ liệu chi tiết/supplier/product không hợp lệ")
        void function20_utcid04_invalidSupplierProductOrQuantityRejected() {
            Product product = activeProduct(); StockDocument document = existingDraft();
            document.setDocumentType(StockDocumentTypeEnum.IMPORT); document.setSupplier(null);
            var detail = new com.lekhoi.smart_warehouse.domain.entity.StockDocumentDetail(); detail.setDocument(document); detail.setProduct(product); detail.setQuantity(2); document.getDetails().add(detail); stubExisting(document);
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleSubmitDocument(10L));
            document.setDocumentType(StockDocumentTypeEnum.EXPORT); document.setSupplier(null); product.setStatus(ProductStatusEnum.INACTIVE);
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleSubmitDocument(10L));
            product.setStatus(ProductStatusEnum.ACTIVE); detail.setQuantity(0);
            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleSubmitDocument(10L));
        }
    }

    @Nested
    @DisplayName("Function21–25 · Trả nháp, hủy, truy vấn phiếu")
    @ExtendWith(MockitoExtension.class)
    class StatusAndQueryCases {
        @Mock
        private StockDocumentRepository documentRepository;

        @Mock
        private InventoryTransactionRepository transactionRepository;

        @InjectMocks
        private StockDocumentService stockDocumentService;

        private StockDocument mockDocument;

        @BeforeEach
        void setUp() {
            mockDocument = new StockDocument();
            mockDocument.setId(1L);
        }

        @Test
        @DisplayName("Function21 · UTCID01 – Phiếu PENDING_CHECK")
        void function21_utcid01_success() {
            mockDocument.setStatus(StockDocumentStatusEnum.PENDING_CHECK);
            when(documentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(mockDocument));

            StockDocumentDTO.Response response = stockDocumentService.handleReturnToDraft(1L);

            assertEquals(StockDocumentStatusEnum.DRAFT, mockDocument.getStatus());
            assertNotNull(response);
        }

        @Test
        @DisplayName("Function21 · UTCID02 – Phiếu ở trạng thái khác")
        void function21_utcid02_wrongStatusThrowsException() {
            mockDocument.setStatus(StockDocumentStatusEnum.COMPLETED);
            when(documentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(mockDocument));

            assertThrows(RuntimeException.class, () -> {
                stockDocumentService.handleReturnToDraft(1L);
            });
            assertEquals(StockDocumentStatusEnum.COMPLETED, mockDocument.getStatus());
        }

        @Test
        @DisplayName("Function21 · UTCID03 – Không tìm thấy phiếu")
        void function21_utcid03_notFoundThrowsException() {
            when(documentRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

            assertThrows(RuntimeException.class, () -> {
                stockDocumentService.handleReturnToDraft(99L);
            });
        }

        @Test
        @DisplayName("Function22 · UTCID01 – Hủy phiếu DRAFT")
        void function22_utcid01_draftStatusSuccess() {
            mockDocument.setStatus(StockDocumentStatusEnum.DRAFT);
            when(documentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(mockDocument));

            StockDocumentDTO.Response response = stockDocumentService.handleCancelDocument(1L);

            assertEquals(StockDocumentStatusEnum.CANCELLED, mockDocument.getStatus());
            assertNotNull(response);
        }

        @Test
        @DisplayName("Function22 · UTCID02 – Hủy phiếu PENDING_CHECK")
        void function22_utcid02_pendingCheckStatusSuccess() {
            mockDocument.setStatus(StockDocumentStatusEnum.PENDING_CHECK);
            when(documentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(mockDocument));

            StockDocumentDTO.Response response = stockDocumentService.handleCancelDocument(1L);

            assertEquals(StockDocumentStatusEnum.CANCELLED, mockDocument.getStatus());
            assertNotNull(response);
        }

        @Test
        @DisplayName("Function22 · UTCID03 – Hủy phiếu COMPLETED/RECORDED")
        void function22_utcid03_invalidStatusThrowsException() {
            mockDocument.setStatus(StockDocumentStatusEnum.COMPLETED);
            when(documentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(mockDocument));

            IllegalStateException exception = assertThrows(IllegalStateException.class, () -> {
                stockDocumentService.handleCancelDocument(1L);
            });
            assertEquals("This document cannot be cancelled", exception.getMessage());
            assertEquals(StockDocumentStatusEnum.COMPLETED, mockDocument.getStatus());
        }

        @Test
        @DisplayName("Function22 · UTCID04 – Không tìm thấy phiếu")
        void function22_utcid04_notFoundThrowsException() {
            when(documentRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

            assertThrows(RuntimeException.class, () -> {
                stockDocumentService.handleCancelDocument(99L);
            });
        }

        @Test
        @DisplayName("Function23 · UTCID02 – ID tồn tại không có chi tiết")
        void function23_utcid02_success() {
            when(documentRepository.findWithDetailsById(1L)).thenReturn(Optional.of(mockDocument));

            StockDocumentDTO.Response response = stockDocumentService.handleGetDocumentById(1L);

            assertNotNull(response);
        }

        @Test
        @DisplayName("Function23 · UTCID03 – ID không tồn tại")
        void function23_utcid03_notFoundThrowsException() {
            when(documentRepository.findWithDetailsById(99L)).thenReturn(Optional.empty());

            assertThrows(RuntimeException.class, () -> {
                stockDocumentService.handleGetDocumentById(99L);
            });
        }

        @Test
        @DisplayName("Function24 · UTCID02 – Không đặt loại phiếu/trạng thái")
        void function24_utcid02_success() {
            org.springframework.data.domain.Page<StockDocument> page = new org.springframework.data.domain.PageImpl<>(java.util.List.of(mockDocument));
            when(documentRepository.findFiltered(any(), any(), any())).thenReturn(page);

            var result = stockDocumentService.handleGetAllDocuments(1, 10, null, null);

            assertNotNull(result);
            assertEquals(1, result.getMeta().getTotal());
        }

        @Test
        @DisplayName("Function24 · Extra – Từ chối tham số phân trang không hợp lệ (current < 1, pageSize ngoài 1..100)")
        void function24_extra_invalidPaginationThrowsException() {
            assertThrows(IllegalArgumentException.class, () -> {
                stockDocumentService.handleGetAllDocuments(0, 10, null, null);
            });

            assertThrows(IllegalArgumentException.class, () -> {
                stockDocumentService.handleGetAllDocuments(1, 0, null, null);
            });

            assertThrows(IllegalArgumentException.class, () -> {
                stockDocumentService.handleGetAllDocuments(1, 101, null, null);
            });
        }

        @Test
        @DisplayName("Function25 · UTCID02 – Phiếu tồn tại chưa có giao dịch")
        void function25_utcid02_success() {
            when(documentRepository.existsById(1L)).thenReturn(true);
            when(transactionRepository.findByDocumentId(1L)).thenReturn(java.util.List.of());

            var result = stockDocumentService.handleGetTransactions(1L);

            assertNotNull(result);
            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("Function25 · UTCID03 – Phiếu không tồn tại")
        void function25_utcid03_notFoundThrowsException() {
            when(documentRepository.existsById(99L)).thenReturn(false);

            assertThrows(RuntimeException.class, () -> {
                stockDocumentService.handleGetTransactions(99L);
            });
        }
    }

    @Nested
    @DisplayName("Function19, Function23–25 · Bộ test bổ sung (Lab 4)")
    @ExtendWith(MockitoExtension.class)
    class AdditionalCases {
        @Mock private StockDocumentRepository documentRepository;
        @Mock private InventoryTransactionRepository transactionRepository;
        @Mock private InventoryRepository inventoryRepository;
        @Mock private ProductRepository productRepository;
        @Mock private SupplierRepository supplierRepository;
        @Mock private LowStockAlertService lowStockAlertService;
        @Mock private AuthorityService authorityService;
        @InjectMocks private StockDocumentService stockDocumentService;

        private Product product(long id, String code) {
            Product product = Product.builder().productCode(code).productName("Product " + id).unit("unit")
                .status(ProductStatusEnum.ACTIVE).minStockThreshold(3).build();
            product.setId(id);
            return product;
        }

        private StockDocument document(long id, StockDocumentTypeEnum type, StockDocumentStatusEnum status) {
            StockDocument document = new StockDocument();
            document.setId(id);
            document.setDocumentCode("DOC-" + id);
            document.setDocumentType(type);
            document.setDocumentDate(LocalDate.of(2026, 10, 20));
            document.setStatus(status);
            document.setDetails(new ArrayList<>());
            return document;
        }

        private StockDocumentDetail detail(long id, StockDocument document, Product product, int quantity) {
            StockDocumentDetail detail = new StockDocumentDetail();
            detail.setId(id);
            detail.setDocument(document);
            detail.setProduct(product);
            detail.setQuantity(quantity);
            return detail;
        }

        @Test
        @DisplayName("Function19 · UTCID07 – Supplier nhập kho inactive")
        void function19_utcid07_importWithInactiveSupplierIsRejectedWithoutMutation() {
            StockDocument draft = document(10L, StockDocumentTypeEnum.EXPORT, StockDocumentStatusEnum.DRAFT);
            draft.setDocumentCode("OLD");
            Supplier inactive = Supplier.builder().supplierCode("S-1").supplierName("Supplier")
                .status(SupplierStatusEnum.INACTIVE).build();
            inactive.setId(2L);
            when(documentRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(draft));
            when(documentRepository.existsByDocumentCodeAndIdNot("NEW", 10L)).thenReturn(false);
            when(supplierRepository.findById(2L)).thenReturn(Optional.of(inactive));
            StockDocumentDTO.UpdateRequest request = new StockDocumentDTO.UpdateRequest(10L, "NEW", StockDocumentTypeEnum.IMPORT,
                2L, LocalDate.of(2026, 10, 21), "note", List.of(new StockDocumentDTO.DetailRequest(1L, 5)));

            assertThrows(IllegalStateException.class, () -> stockDocumentService.handleUpdateDraft(request));
            assertEquals("OLD", draft.getDocumentCode());
            assertEquals(StockDocumentTypeEnum.EXPORT, draft.getDocumentType());
            verify(productRepository, never()).findById(any());
            verify(documentRepository, never()).flush();
        }

        @Test
        @DisplayName("Function23 · UTCID01 – ID tồn tại có chi tiết")
        void function23_utcid01_returnsDocumentWithAllDetails() {
            StockDocument doc = document(20L, StockDocumentTypeEnum.EXPORT, StockDocumentStatusEnum.DRAFT);
            doc.getDetails().add(detail(201L, doc, product(1L, "SP-A"), 4));
            doc.getDetails().add(detail(202L, doc, product(2L, "SP-B"), 6));
            when(documentRepository.findWithDetailsById(20L)).thenReturn(Optional.of(doc));

            StockDocumentDTO.Response response = stockDocumentService.handleGetDocumentById(20L);

            assertEquals(20L, response.id());
            assertEquals("DOC-20", response.documentCode());
            assertEquals(2, response.details().size());
            assertEquals("SP-A", response.details().get(0).productCode());
            assertEquals(4, response.details().get(0).quantity());
            assertEquals("SP-B", response.details().get(1).productCode());
            assertEquals(6, response.details().get(1).quantity());
        }

        @Test
        @DisplayName("Function24 · UTCID01 – Lọc phiếu nhập đã hoàn tất")
        void function24_utcid01_filtersCompletedImportDocuments() {
            StockDocument doc = document(30L, StockDocumentTypeEnum.IMPORT, StockDocumentStatusEnum.COMPLETED);
            when(documentRepository.findFiltered(eq(StockDocumentTypeEnum.IMPORT), eq(StockDocumentStatusEnum.COMPLETED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(doc)));

            var result = stockDocumentService.handleGetAllDocuments(1, 10, StockDocumentTypeEnum.IMPORT, StockDocumentStatusEnum.COMPLETED);

            ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
            verify(documentRepository).findFiltered(eq(StockDocumentTypeEnum.IMPORT), eq(StockDocumentStatusEnum.COMPLETED), pageable.capture());
            assertEquals(Sort.Direction.DESC, pageable.getValue().getSort().getOrderFor("id").getDirection());
            assertEquals(1, result.getResult().size());
            assertEquals(StockDocumentTypeEnum.IMPORT, result.getResult().get(0).documentType());
            assertEquals(StockDocumentStatusEnum.COMPLETED, result.getResult().get(0).status());
        }

        @Test
        @DisplayName("Function24 · UTCID03 – Lọc phiếu xuất đang chờ xác nhận")
        void function24_utcid03_filtersPendingExportDocuments() {
            StockDocument doc = document(31L, StockDocumentTypeEnum.EXPORT, StockDocumentStatusEnum.PENDING_CHECK);
            when(documentRepository.findFiltered(eq(StockDocumentTypeEnum.EXPORT), eq(StockDocumentStatusEnum.PENDING_CHECK), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(doc)));

            var result = stockDocumentService.handleGetAllDocuments(1, 10, StockDocumentTypeEnum.EXPORT, StockDocumentStatusEnum.PENDING_CHECK);

            assertEquals(1, result.getResult().size());
            assertTrue(result.getResult().stream().allMatch(d ->
                d.documentType() == StockDocumentTypeEnum.EXPORT && d.status() == StockDocumentStatusEnum.PENDING_CHECK));
        }

        @Test
        @DisplayName("Function24 · UTCID04 – Lọc phiếu nhập đã hủy")
        void function24_utcid04_filtersCancelledImportDocuments() {
            StockDocument doc = document(32L, StockDocumentTypeEnum.IMPORT, StockDocumentStatusEnum.CANCELLED);
            when(documentRepository.findFiltered(eq(StockDocumentTypeEnum.IMPORT), eq(StockDocumentStatusEnum.CANCELLED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(doc)));

            var result = stockDocumentService.handleGetAllDocuments(1, 10, StockDocumentTypeEnum.IMPORT, StockDocumentStatusEnum.CANCELLED);

            assertEquals(StockDocumentStatusEnum.CANCELLED, result.getResult().get(0).status());
            assertEquals(1, result.getMeta().getTotal());
        }

        @Test
        @DisplayName("Function24 · UTCID05 – Không có phiếu khớp loại/trạng thái")
        void function24_utcid05_noMatchingDocumentsReturnsEmptyPage() {
            when(documentRepository.findFiltered(eq(StockDocumentTypeEnum.EXPORT), eq(StockDocumentStatusEnum.COMPLETED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

            var result = stockDocumentService.handleGetAllDocuments(1, 10, StockDocumentTypeEnum.EXPORT, StockDocumentStatusEnum.COMPLETED);

            assertTrue(result.getResult().isEmpty());
            assertEquals(0, result.getMeta().getTotal());
        }

        @Test
        @DisplayName("Function25 · UTCID01 – Phiếu tồn tại có giao dịch")
        void function25_utcid01_mapsAllTransactionFieldsOfDocument() {
            StockDocument doc = document(20L, StockDocumentTypeEnum.IMPORT, StockDocumentStatusEnum.COMPLETED);
            Product spA = product(1L, "SP-A");
            Product spB = product(2L, "SP-B");
            Instant createdAt = Instant.parse("2026-10-20T03:00:00Z");

            InventoryTransaction t1 = new InventoryTransaction();
            t1.setId(501L); t1.setProduct(spA); t1.setDocumentDetail(detail(201L, doc, spA, 5));
            t1.setTransactionType(InventoryTransactionTypeEnum.IMPORT);
            t1.setQuantityBefore(10); t1.setQuantityAfter(15); t1.setQuantityChange(5); t1.setCreatedAt(createdAt);

            InventoryTransaction t2 = new InventoryTransaction();
            t2.setId(502L); t2.setProduct(spB); t2.setDocumentDetail(detail(202L, doc, spB, 2));
            t2.setTransactionType(InventoryTransactionTypeEnum.IMPORT);
            t2.setQuantityBefore(0); t2.setQuantityAfter(2); t2.setQuantityChange(2); t2.setCreatedAt(createdAt);

            when(documentRepository.existsById(20L)).thenReturn(true);
            when(transactionRepository.findByDocumentId(20L)).thenReturn(List.of(t1, t2));

            var result = stockDocumentService.handleGetTransactions(20L);

            assertEquals(2, result.size());
            var first = result.get(0);
            assertEquals(501L, first.id());
            assertEquals(1L, first.productId());
            assertEquals("SP-A", first.productCode());
            assertEquals(201L, first.documentDetailId());
            assertEquals(InventoryTransactionTypeEnum.IMPORT, first.transactionType());
            assertEquals(10, first.quantityBefore());
            assertEquals(15, first.quantityAfter());
            assertEquals(5, first.quantityChange());
            assertEquals(createdAt, first.createdAt());
            assertEquals("SP-B", result.get(1).productCode());
        }
    }
}
