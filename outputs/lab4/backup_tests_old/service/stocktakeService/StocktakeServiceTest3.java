package com.lekhoi.smart_warehouse.service.stocktakeService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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

import com.lekhoi.smart_warehouse.domain.dto.StocktakeDTO;
import com.lekhoi.smart_warehouse.domain.entity.Inventory;
import com.lekhoi.smart_warehouse.domain.entity.Product;
import com.lekhoi.smart_warehouse.domain.entity.Stocktake;
import com.lekhoi.smart_warehouse.domain.entity.StocktakeDetail;
import com.lekhoi.smart_warehouse.repository.InventoryRepository;
import com.lekhoi.smart_warehouse.repository.InventoryTransactionRepository;
import com.lekhoi.smart_warehouse.repository.StocktakeRepository;
import com.lekhoi.smart_warehouse.service.AuthorityService;
import com.lekhoi.smart_warehouse.service.LowStockAlertService;
import com.lekhoi.smart_warehouse.service.StocktakeService;
import com.lekhoi.smart_warehouse.util.constant.ProductStatusEnum;
import com.lekhoi.smart_warehouse.util.constant.StocktakeStatusEnum;
import com.lekhoi.smart_warehouse.util.error.ExceptionCustom.IdInvalidException;

/**
 * Lab 3/4 - Unit test bổ sung cho StocktakeService (Function26 - Function30)
 * cho các UTC chưa có test trong StocktakeServiceTest2.
 */
@ExtendWith(MockitoExtension.class)
class StocktakeServiceTest3 {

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

    // ===== FUNCTION 26: handleCreateStocktake =====

    @Test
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
    void function26_utcid05_emptyDetailsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> stocktakeService.handleCreateStocktake(createRequest(List.of())));
        verify(stocktakeRepository, never()).saveAndFlush(any());
    }

    @Test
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
    void function26_utcid07_negativeActualQuantityIsRejected() {
        authenticate();

        assertThrows(IllegalArgumentException.class, () -> stocktakeService.handleCreateStocktake(
            createRequest(List.of(new StocktakeDTO.DetailRequest(1L, -1, null)))));
        verify(inventoryRepository, never()).findWithProductByProductId(any());
        verify(stocktakeRepository, never()).saveAndFlush(any());
    }

    @Test
    void function26_utcid08_unknownProductIsRejected() {
        authenticate();
        when(inventoryRepository.findWithProductByProductId(999L)).thenReturn(Optional.empty());

        assertThrows(IdInvalidException.class, () -> stocktakeService.handleCreateStocktake(
            createRequest(List.of(new StocktakeDTO.DetailRequest(999L, 5, null)))));
        verify(stocktakeRepository, never()).saveAndFlush(any());
    }

    @Test
    void function26_utcid09_negativeSystemSnapshotIsRejected() {
        authenticate();
        Product spA = product(1L, "SP-A");
        when(inventoryRepository.findWithProductByProductId(1L)).thenReturn(Optional.of(inventory(spA, -1)));

        assertThrows(IllegalStateException.class, () -> stocktakeService.handleCreateStocktake(
            createRequest(List.of(new StocktakeDTO.DetailRequest(1L, 5, null)))));
        verify(stocktakeRepository, never()).saveAndFlush(any());
    }

    // ===== FUNCTION 27: handleUpdateDraft =====

    @Test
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
    void function27_utcid02_zeroActualQuantityIsAccepted() {
        StocktakeDetail detail = addDetail(draft, product(1L, "SP-A"), 10, 10);
        when(stocktakeRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(draft));

        stocktakeService.handleUpdateDraft(new StocktakeDTO.UpdateRequest(10L,
            List.of(new StocktakeDTO.CountUpdateRequest(1L, 0, null))));

        assertEquals(0, detail.getQuantityActual());
        assertEquals(-10, detail.getQuantityDifference());
    }

    @Test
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
    void function27_utcid04_productNotInOriginalStocktakeIsRejected() {
        StocktakeDetail detail = addDetail(draft, product(1L, "SP-A"), 10, 10);
        when(stocktakeRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(draft));

        assertThrows(IdInvalidException.class, () -> stocktakeService.handleUpdateDraft(new StocktakeDTO.UpdateRequest(10L,
            List.of(new StocktakeDTO.CountUpdateRequest(2L, 13, null)))));
        assertEquals(10, detail.getQuantityActual());
    }

    @Test
    void function27_utcid05_negativeActualQuantityIsRejected() {
        StocktakeDetail detail = addDetail(draft, product(1L, "SP-A"), 10, 10);
        when(stocktakeRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(draft));

        assertThrows(IllegalArgumentException.class, () -> stocktakeService.handleUpdateDraft(new StocktakeDTO.UpdateRequest(10L,
            List.of(new StocktakeDTO.CountUpdateRequest(1L, -1, null)))));
        assertEquals(10, detail.getQuantityActual());
    }

    @Test
    void function27_utcid06_missingStocktakeThrows() {
        when(stocktakeRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

        assertThrows(IdInvalidException.class, () -> stocktakeService.handleUpdateDraft(new StocktakeDTO.UpdateRequest(999L,
            List.of(new StocktakeDTO.CountUpdateRequest(1L, 1, null)))));
    }

    // ===== FUNCTION 28: handleCancelStocktake =====

    @Test
    void function28_utcid03_missingStocktakeThrows() {
        when(stocktakeRepository.findByIdForUpdate(999L)).thenReturn(Optional.empty());

        assertThrows(IdInvalidException.class, () -> stocktakeService.handleCancelStocktake(999L));
    }

    @Test
    void function28_utcid04_alreadyCancelledStocktakeIsRejected() {
        draft.setStatus(StocktakeStatusEnum.CANCELLED);
        when(stocktakeRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(draft));

        assertThrows(IllegalStateException.class, () -> stocktakeService.handleCancelStocktake(10L));
        assertEquals(StocktakeStatusEnum.CANCELLED, draft.getStatus());
    }

    // ===== FUNCTION 29: handleGetStocktakeById =====

    @Test
    void function29_utcid03_nullIdIsRejected() {
        when(stocktakeRepository.findWithDetailsById(isNull())).thenReturn(Optional.empty());

        assertThrows(IdInvalidException.class, () -> stocktakeService.handleGetStocktakeById(null));
    }

    // ===== FUNCTION 30: handleGetAllStocktakes =====

    private Stocktake stocktake(long id, StocktakeStatusEnum status) {
        Stocktake stocktake = new Stocktake();
        stocktake.setId(id);
        stocktake.setStocktakeCode("ST-" + id);
        stocktake.setStocktakeDate(COUNT_DATE);
        stocktake.setStatus(status);
        return stocktake;
    }

    @Test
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
    void function30_utcid03_filtersCompletedStocktakes() {
        when(stocktakeRepository.findFiltered(eq(StocktakeStatusEnum.COMPLETED), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(stocktake(3L, StocktakeStatusEnum.COMPLETED))));

        var result = stocktakeService.handleGetAllStocktakes(1, 10, StocktakeStatusEnum.COMPLETED);

        assertEquals(StocktakeStatusEnum.COMPLETED, result.getResult().get(0).status());
    }

    @Test
    void function30_utcid04_filtersCancelledStocktakes() {
        when(stocktakeRepository.findFiltered(eq(StocktakeStatusEnum.CANCELLED), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(stocktake(4L, StocktakeStatusEnum.CANCELLED))));

        var result = stocktakeService.handleGetAllStocktakes(1, 10, StocktakeStatusEnum.CANCELLED);

        assertEquals(StocktakeStatusEnum.CANCELLED, result.getResult().get(0).status());
    }

    @Test
    void function30_utcid05_noDraftStocktakesReturnsEmptyPage() {
        when(stocktakeRepository.findFiltered(eq(StocktakeStatusEnum.DRAFT), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of()));

        var result = stocktakeService.handleGetAllStocktakes(1, 10, StocktakeStatusEnum.DRAFT);

        assertTrue(result.getResult().isEmpty());
        assertEquals(0, result.getMeta().getTotal());
    }

    @Test
    void function30_utcid06_noStocktakesAtAllReturnsEmptyPage() {
        when(stocktakeRepository.findFiltered(isNull(), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of()));

        var result = stocktakeService.handleGetAllStocktakes(1, 10, null);

        assertTrue(result.getResult().isEmpty());
        assertEquals(0, result.getMeta().getTotal());
    }
}
