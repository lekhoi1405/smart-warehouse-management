package com.lekhoi.smart_warehouse.service;

import com.lekhoi.smart_warehouse.domain.entity.Inventory;
import com.lekhoi.smart_warehouse.domain.entity.Product;
import com.lekhoi.smart_warehouse.repository.InventoryRepository;
import com.lekhoi.smart_warehouse.util.constant.ProductStatusEnum;
import com.lekhoi.smart_warehouse.util.constant.StockLevelEnum;
import com.lekhoi.smart_warehouse.util.error.ExceptionCustom.IdInvalidException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit test cho InventoryService – Function15–17 (Lab 2 / Lab 3, SE113).
 * Quy ước tên: functionXX_utcidYY_moTa → sheet FunctionXX, cột UTCIDYY trong Lab2_Final.xlsx;
 * functionXX_extra_moTa là test bổ sung không thuộc UTC nào.
 */
@DisplayName("InventoryService – Function15–17")
class InventoryServiceTest {

    @Nested
    @DisplayName("Function15–17 · Bộ test gốc (Lab 3)")
    @ExtendWith(MockitoExtension.class)
    class CoreCases {
        @Mock private InventoryRepository inventoryRepository;
        @InjectMocks private InventoryService inventoryService;

        private Product product;
        private Inventory inventory;

        @BeforeEach
        void setUp() {
            product = Product.builder().productCode("P-01").productName("Rice").unit("bag")
                .status(ProductStatusEnum.ACTIVE).minStockThreshold(5).build();
            product.setId(1L);
            inventory = Inventory.builder().product(product).quantityOnHand(3).build();
            inventory.setId(10L);
        }

        @Test
        @DisplayName("Function15 · UTCID01 – Khởi tạo tồn cho sản phẩm mới")
        void function15_utcid01_savesZeroQuantityInventory() {
            inventoryService.initializeForProduct(product);
            verify(inventoryRepository).save(argThat(saved -> saved.getProduct() == product && saved.getQuantityOnHand() == 0));
        }

        @Test
        @DisplayName("Function16 · UTCID01 – Sản phẩm có inventory")
        void function16_utcid01_mapsLowStockInventory() {
            when(inventoryRepository.findWithProductByProductId(1L)).thenReturn(Optional.of(inventory));

            var result = inventoryService.handleGetInventoryByProductId(1L);

            assertEquals(1L, result.productId());
            assertEquals(3, result.quantityOnHand());
            assertEquals(StockLevelEnum.LOW, result.stockLevel());
        }

        @Test
        @DisplayName("Function16 · UTCID02 – Tồn kho bằng 0")
        void function16_utcid02_mapsOutOfStockAndNormalLevels() {
            when(inventoryRepository.findWithProductByProductId(1L)).thenReturn(Optional.of(inventory));
            inventory.setQuantityOnHand(0);
            assertEquals(StockLevelEnum.OUT_OF_STOCK, inventoryService.handleGetInventoryByProductId(1L).stockLevel());

            inventory.setQuantityOnHand(6);
            assertEquals(StockLevelEnum.NORMAL, inventoryService.handleGetInventoryByProductId(1L).stockLevel());
        }

        @Test
        @DisplayName("Function16 · UTCID03 – Không có inventory cho productId")
        void function16_utcid03_missingInventoryThrows() {
            when(inventoryRepository.findWithProductByProductId(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> inventoryService.handleGetInventoryByProductId(99L));
        }

        @Test
        @DisplayName("Function17 · UTCID01 – Tìm kiếm với nhiều bộ lọc")
        void function17_utcid01_trimsFiltersAndMapsResults() {
            when(inventoryRepository.searchInventories(eq("rice"), eq("P-01"), eq("Food"), eq(ProductStatusEnum.ACTIVE), any()))
                .thenReturn(new PageImpl<>(List.of(inventory)));

            var result = inventoryService.handleSearchInventories(1, 10, " rice ", " P-01 ", " Food ", ProductStatusEnum.ACTIVE);

            assertEquals(1, result.getMeta().getTotal());
            assertEquals("P-01", result.getResult().get(0).productCode());
            assertEquals(StockLevelEnum.LOW, result.getResult().get(0).stockLevel());
        }

        @Test
        @DisplayName("Function17 · UTCID03 – ProductCode/category chỉ có khoảng trắng")
        void function17_utcid03_blankFiltersBecomeNullAndKeywordDefaultsEmpty() {
            when(inventoryRepository.searchInventories(eq(""), isNull(), isNull(), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of()));

            var result = inventoryService.handleSearchInventories(1, 10, null, "  ", " ", null);

            assertTrue(result.getResult().isEmpty());
            assertEquals(0, result.getMeta().getTotal());
        }

        @Test
        @DisplayName("Function17 · Extra – Từ chối tham số phân trang không hợp lệ (current < 1, pageSize ngoài 1..100)")
        void function17_extra_rejectsInvalidPagination() {
            assertThrows(IllegalArgumentException.class, () -> inventoryService.handleSearchInventories(0, 10, null, null, null, null));
            assertThrows(IllegalArgumentException.class, () -> inventoryService.handleSearchInventories(1, 0, null, null, null, null));
            assertThrows(IllegalArgumentException.class, () -> inventoryService.handleSearchInventories(1, 101, null, null, null, null));
        }
    }

    @Nested
    @DisplayName("Function15, Function17 · Bộ test bổ sung (Lab 4)")
    @ExtendWith(MockitoExtension.class)
    class AdditionalCases {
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

        @Test
        @DisplayName("Function15 · UTCID02 – Sản phẩm chưa có ID do chưa persist")
        void function15_utcid02_productWithoutIdStillGetsZeroQuantityInventory() {
            Product notPersisted = Product.builder().productCode("SP-NEW").productName("Mới").unit("bag")
                .status(ProductStatusEnum.ACTIVE).minStockThreshold(1).build();

            inventoryService.initializeForProduct(notPersisted);

            verify(inventoryRepository).save(argThat(saved ->
                saved.getProduct() == notPersisted && saved.getQuantityOnHand() == 0));
        }

        @Test
        @DisplayName("Function17 · UTCID02 – Keyword, productCode và category null")
        void function17_utcid02_nullFiltersBecomeEmptyKeywordAndNullFilters() {
            when(inventoryRepository.searchInventories(eq(""), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(inventory)));

            var result = inventoryService.handleSearchInventories(1, 10, null, null, null, null);

            assertEquals(1, result.getResult().size());
            assertEquals("SP-A", result.getResult().get(0).productCode());
            assertEquals(8, result.getResult().get(0).quantityOnHand());
        }

        @Test
        @DisplayName("Function17 · UTCID04 – ProductCode không tồn tại")
        void function17_utcid04_unknownProductCodeReturnsEmptyList() {
            when(inventoryRepository.searchInventories(eq(""), eq("NO-SUCH-CODE"), isNull(), eq(ProductStatusEnum.ACTIVE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

            var result = inventoryService.handleSearchInventories(1, 10, null, "NO-SUCH-CODE", null, ProductStatusEnum.ACTIVE);

            assertTrue(result.getResult().isEmpty());
            assertEquals(0, result.getMeta().getTotal());
        }

        @Test
        @DisplayName("Function17 · UTCID05 – Lọc theo product status INACTIVE")
        void function17_utcid05_inactiveProductStatusFilterIsPassedToRepository() {
            product.setStatus(ProductStatusEnum.INACTIVE);
            when(inventoryRepository.searchInventories(eq(""), isNull(), isNull(), eq(ProductStatusEnum.INACTIVE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(inventory)));

            var result = inventoryService.handleSearchInventories(1, 10, null, null, null, ProductStatusEnum.INACTIVE);

            assertEquals(1, result.getResult().size());
            assertEquals(ProductStatusEnum.INACTIVE, result.getResult().get(0).productStatus());
        }
    }
}
