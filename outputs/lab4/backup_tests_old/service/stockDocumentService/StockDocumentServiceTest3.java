package com.lekhoi.smart_warehouse.service.stockDocumentService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.lekhoi.smart_warehouse.domain.dto.StockDocumentDTO;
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

/**
 * Lab 3/4 - Unit test bổ sung cho StockDocumentService
 * (Function19 UTCID07, Function23 UTCID01, Function24 UTCID01/03/04/05, Function25 UTCID01).
 */
@ExtendWith(MockitoExtension.class)
class StockDocumentServiceTest3 {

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

    // ===== FUNCTION 19: handleUpdateDraft =====

    @Test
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

    // ===== FUNCTION 23: handleGetDocumentById =====

    @Test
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

    // ===== FUNCTION 24: handleGetAllDocuments =====

    @Test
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
    void function24_utcid04_filtersCancelledImportDocuments() {
        StockDocument doc = document(32L, StockDocumentTypeEnum.IMPORT, StockDocumentStatusEnum.CANCELLED);
        when(documentRepository.findFiltered(eq(StockDocumentTypeEnum.IMPORT), eq(StockDocumentStatusEnum.CANCELLED), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(doc)));

        var result = stockDocumentService.handleGetAllDocuments(1, 10, StockDocumentTypeEnum.IMPORT, StockDocumentStatusEnum.CANCELLED);

        assertEquals(StockDocumentStatusEnum.CANCELLED, result.getResult().get(0).status());
        assertEquals(1, result.getMeta().getTotal());
    }

    @Test
    void function24_utcid05_noMatchingDocumentsReturnsEmptyPage() {
        when(documentRepository.findFiltered(eq(StockDocumentTypeEnum.EXPORT), eq(StockDocumentStatusEnum.COMPLETED), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of()));

        var result = stockDocumentService.handleGetAllDocuments(1, 10, StockDocumentTypeEnum.EXPORT, StockDocumentStatusEnum.COMPLETED);

        assertTrue(result.getResult().isEmpty());
        assertEquals(0, result.getMeta().getTotal());
    }

    // ===== FUNCTION 25: handleGetTransactions =====

    @Test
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
