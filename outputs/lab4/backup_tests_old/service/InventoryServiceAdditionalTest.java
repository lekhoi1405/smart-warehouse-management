package com.lekhoi.smart_warehouse.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.lekhoi.smart_warehouse.domain.entity.Inventory;
import com.lekhoi.smart_warehouse.domain.entity.Product;
import com.lekhoi.smart_warehouse.repository.InventoryRepository;
import com.lekhoi.smart_warehouse.util.constant.ProductStatusEnum;

/**
 * Lab 3/4 - Unit test bổ sung cho InventoryService (Function15, Function17).
 */
@ExtendWith(MockitoExtension.class)
class InventoryServiceAdditionalTest {

    @Mock private InventoryRepository inventoryRepository;
    @InjectMocks private InventoryService inventoryService;

    private Product product;
    private Inventory inventory;

    @BeforeEach
    void setUp() {
        product = Product.builder().productCode("SP-A").productName("Gạo").category("Thực phẩm").unit("bag")
            .status(ProductStatusEnum.ACTIVE).minStockThreshold(5).build();
        product.setId(21L);
        inventory = Inventory.builder().product(product).quantityOnHand(8).build();
        inventory.setId(30L);
    }

    // ===== FUNCTION 15: initializeForProduct =====

    @Test
    void function15_utcid02_productWithoutIdStillGetsZeroQuantityInventory() {
        Product notPersisted = Product.builder().productCode("SP-NEW").productName("Mới").unit("bag")
            .status(ProductStatusEnum.ACTIVE).minStockThreshold(1).build();

        inventoryService.initializeForProduct(notPersisted);

        verify(inventoryRepository).save(argThat(saved ->
            saved.getProduct() == notPersisted && saved.getQuantityOnHand() == 0));
    }

    // ===== FUNCTION 17: handleSearchInventories =====

    @Test
    void function17_utcid02_nullFiltersBecomeEmptyKeywordAndNullFilters() {
        when(inventoryRepository.searchInventories(eq(""), isNull(), isNull(), isNull(), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(inventory)));

        var result = inventoryService.handleSearchInventories(1, 10, null, null, null, null);

        assertEquals(1, result.getResult().size());
        assertEquals("SP-A", result.getResult().get(0).productCode());
        assertEquals(8, result.getResult().get(0).quantityOnHand());
    }

    @Test
    void function17_utcid04_unknownProductCodeReturnsEmptyList() {
        when(inventoryRepository.searchInventories(eq(""), eq("NO-SUCH-CODE"), isNull(), eq(ProductStatusEnum.ACTIVE), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of()));

        var result = inventoryService.handleSearchInventories(1, 10, null, "NO-SUCH-CODE", null, ProductStatusEnum.ACTIVE);

        assertTrue(result.getResult().isEmpty());
        assertEquals(0, result.getMeta().getTotal());
    }

    @Test
    void function17_utcid05_inactiveProductStatusFilterIsPassedToRepository() {
        product.setStatus(ProductStatusEnum.INACTIVE);
        when(inventoryRepository.searchInventories(eq(""), isNull(), isNull(), eq(ProductStatusEnum.INACTIVE), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(inventory)));

        var result = inventoryService.handleSearchInventories(1, 10, null, null, null, ProductStatusEnum.INACTIVE);

        assertEquals(1, result.getResult().size());
        assertEquals(ProductStatusEnum.INACTIVE, result.getResult().get(0).productStatus());
    }
}
