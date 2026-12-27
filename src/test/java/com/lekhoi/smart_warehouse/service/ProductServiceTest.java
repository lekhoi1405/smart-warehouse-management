package com.lekhoi.smart_warehouse.service;

import com.lekhoi.smart_warehouse.domain.dto.ProductDTO;
import com.lekhoi.smart_warehouse.domain.entity.Product;
import com.lekhoi.smart_warehouse.repository.ProductRepository;
import com.lekhoi.smart_warehouse.service.mapper.ProductMapper;
import com.lekhoi.smart_warehouse.util.constant.ProductStatusEnum;
import com.lekhoi.smart_warehouse.util.error.ExceptionCustom.AlreadyExistsException;
import com.lekhoi.smart_warehouse.util.error.ExceptionCustom.IdInvalidException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit test cho ProductService – Function05–09 (Lab 2 / Lab 3, SE113).
 * Quy ước tên: functionXX_utcidYY_moTa → sheet FunctionXX, cột UTCIDYY trong Lab2_Final.xlsx;
 * functionXX_extra_moTa là test bổ sung không thuộc UTC nào.
 */
@DisplayName("ProductService – Function05–09")
class ProductServiceTest {

    @Nested
    @DisplayName("Function05–09 · Bộ test gốc (Lab 3)")
    @ExtendWith(MockitoExtension.class)
    class CoreCases {
        @Mock private ProductRepository productRepository;
        @Mock private ProductMapper productMapper;
        @Mock private InventoryService inventoryService;
        @Mock private LowStockAlertService lowStockAlertService;
        @InjectMocks private ProductService productService;

        private Product product;
        private ProductDTO.Response response;

        @BeforeEach
        void setUp() {
            product = Product.builder()
                .productCode("P-01").productName("Rice").category("Food").unit("bag")
                .description("Rice product").status(ProductStatusEnum.ACTIVE).minStockThreshold(5).build();
            product.setId(1L);
            response = new ProductDTO.Response(1L, "P-01", "Rice", "Food", "bag", "Rice product", ProductStatusEnum.ACTIVE, 5);
        }

        @Test
        @DisplayName("Function05 · UTCID01 – Tạo sản phẩm hợp lệ")
        void function05_utcid01_savesInitializesInventoryAndSynchronizesAlert() {
            ProductDTO.CreateRequest request = new ProductDTO.CreateRequest(" P-01 ", "Rice", "Food", "bag", "Rice product", 5);
            when(productMapper.toEntity(request)).thenReturn(product);
            when(productRepository.save(product)).thenReturn(product);
            when(productMapper.toResponse(product)).thenReturn(response);

            assertEquals(response, productService.handleCreateProduct(request));
            assertEquals("P-01", product.getProductCode());
            assertEquals(ProductStatusEnum.ACTIVE, product.getStatus());
            verify(inventoryService).initializeForProduct(product);
            verify(lowStockAlertService).synchronizeForProduct(1L);
        }

        @Test
        @DisplayName("Function05 · UTCID02 – Mã sản phẩm đã tồn tại")
        void function05_utcid02_duplicateCodeThrows() {
            ProductDTO.CreateRequest request = new ProductDTO.CreateRequest("P-01", "Rice", "Food", "bag", null, 5);
            when(productRepository.existsByProductCode("P-01")).thenReturn(true);
            assertThrows(AlreadyExistsException.class, () -> productService.handleCreateProduct(request));
            verify(productRepository, never()).save(any());
        }

        @Test
        @DisplayName("Function06 · UTCID01 – ID tồn tại")
        void function06_utcid01_returnsMappedProduct() {
            when(productRepository.findById(1L)).thenReturn(Optional.of(product));
            when(productMapper.toResponse(product)).thenReturn(response);
            assertEquals(response, productService.handleGetProductById(1L));
        }

        @Test
        @DisplayName("Function06 · UTCID02 – ID không tồn tại")
        void function06_utcid02_missingProductThrows() {
            when(productRepository.findById(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> productService.handleGetProductById(99L));
        }

        @Test
        @DisplayName("Function07 · UTCID01 – Lọc theo keyword/category và status ACTIVE")
        void function07_utcid01_trimsFiltersAndDefaultsStatus() {
            when(productRepository.searchProducts(eq("rice"), eq("Food"), eq(ProductStatusEnum.ACTIVE), any()))
                .thenReturn(new PageImpl<>(List.of(product)));
            when(productMapper.toResponse(product)).thenReturn(response);

            var result = productService.handleGetAllProducts(1, 10, " rice ", " Food ", null);

            assertEquals(1, result.getMeta().getTotal());
            assertEquals(response, result.getResult().get(0));
        }

        @Test
        @DisplayName("Function07 · Extra – Từ chối tham số phân trang không hợp lệ (current < 1, pageSize ngoài 1..100)")
        void function07_extra_rejectsInvalidPagination() {
            assertThrows(IllegalArgumentException.class, () -> productService.handleGetAllProducts(0, 10, null, null, null));
            assertThrows(IllegalArgumentException.class, () -> productService.handleGetAllProducts(1, 0, null, null, null));
            assertThrows(IllegalArgumentException.class, () -> productService.handleGetAllProducts(1, 101, null, null, null));
        }

        @Test
        @DisplayName("Function08 · UTCID01 – Cập nhật sản phẩm hợp lệ")
        void function08_utcid01_updatesAndSynchronizesAlert() {
            ProductDTO.UpdateRequest request = new ProductDTO.UpdateRequest(1L, " P-02 ", "Rice 2", "Food", "bag", null, ProductStatusEnum.ACTIVE, 6);
            when(productRepository.findById(1L)).thenReturn(Optional.of(product));
            when(productRepository.existsByProductCodeAndIdNot("P-02", 1L)).thenReturn(false);
            when(productMapper.toResponse(product)).thenReturn(response);

            assertEquals(response, productService.handleUpdateProduct(request));
            verify(productMapper).update(request, product);
            assertEquals("P-02", product.getProductCode());
            verify(lowStockAlertService).synchronizeForProduct(1L);
        }

        @Test
        @DisplayName("Function08 · UTCID02 – Không tìm thấy sản phẩm")
        void function08_utcid02_missingProductThrows() {
            ProductDTO.UpdateRequest request = new ProductDTO.UpdateRequest(99L, "P-02", "Rice", "Food", "bag", null, ProductStatusEnum.ACTIVE, 5);
            when(productRepository.findById(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> productService.handleUpdateProduct(request));
        }

        @Test
        @DisplayName("Function08 · UTCID03 – Mã mới trùng với sản phẩm khác")
        void function08_utcid03_duplicateCodeThrows() {
            ProductDTO.UpdateRequest request = new ProductDTO.UpdateRequest(1L, "P-02", "Rice", "Food", "bag", null, ProductStatusEnum.ACTIVE, 5);
            when(productRepository.findById(1L)).thenReturn(Optional.of(product));
            when(productRepository.existsByProductCodeAndIdNot("P-02", 1L)).thenReturn(true);
            assertThrows(AlreadyExistsException.class, () -> productService.handleUpdateProduct(request));
            verify(productMapper, never()).update(any(), any());
        }

        @Test
        @DisplayName("Function09 · UTCID01 – Ngừng sử dụng sản phẩm đang ACTIVE")
        void function09_utcid01_marksProductInactive() {
            when(productRepository.findById(1L)).thenReturn(Optional.of(product));
            productService.handleDeleteProduct(1L);
            assertEquals(ProductStatusEnum.INACTIVE, product.getStatus());
        }

        @Test
        @DisplayName("Function09 · UTCID03 – Không tìm thấy sản phẩm")
        void function09_utcid03_missingProductThrows() {
            when(productRepository.findById(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> productService.handleDeleteProduct(99L));
        }
    }

    @Nested
    @DisplayName("Function05–09 · Bộ test bổ sung (Lab 4)")
    @ExtendWith(MockitoExtension.class)
    class AdditionalCases {
        @Mock private ProductRepository productRepository;
        @Mock private ProductMapper productMapper;
        @Mock private InventoryService inventoryService;
        @Mock private LowStockAlertService lowStockAlertService;
        @InjectMocks private ProductService productService;

        private Product product;
        private ProductDTO.Response response;

        @BeforeEach
        void setUp() {
            product = Product.builder()
                .productCode("P-01").productName("Rice").category("Food").unit("bag")
                .description("Rice product").status(ProductStatusEnum.ACTIVE).minStockThreshold(5).build();
            product.setId(1L);
            response = new ProductDTO.Response(1L, "P-01", "Rice", "Food", "bag", "Rice product", ProductStatusEnum.ACTIVE, 5);
        }

        @Test
        @DisplayName("Function05 · UTCID03 – Mã sản phẩm có khoảng trắng hai đầu")
        void function05_utcid03_trimsProductCodeBeforeUniquenessCheckAndSave() {
            ProductDTO.CreateRequest request = new ProductDTO.CreateRequest("  SKU-A  ", "Gạo", "Thực phẩm", "PCS", null, 5);
            when(productRepository.existsByProductCode("SKU-A")).thenReturn(false);
            when(productMapper.toEntity(request)).thenReturn(product);
            when(productRepository.save(product)).thenReturn(product);
            when(productMapper.toResponse(product)).thenReturn(response);

            productService.handleCreateProduct(request);

            verify(productRepository).existsByProductCode("SKU-A");
            verify(productRepository, never()).existsByProductCode("  SKU-A  ");
            assertEquals("SKU-A", product.getProductCode());
        }

        @Test
        @DisplayName("Function05 · UTCID04 – Ngưỡng cảnh báo bằng 0")
        void function05_utcid04_acceptsZeroMinStockThreshold() {
            ProductDTO.CreateRequest request = new ProductDTO.CreateRequest("SKU-0", "Muối", "Thực phẩm", "PCS", null, 0);
            Product zero = Product.builder().productCode("SKU-0").productName("Muối").category("Thực phẩm")
                .unit("PCS").minStockThreshold(0).build();
            zero.setId(13L);
            ProductDTO.Response zeroResponse = new ProductDTO.Response(13L, "SKU-0", "Muối", "Thực phẩm", "PCS", null, ProductStatusEnum.ACTIVE, 0);
            when(productMapper.toEntity(request)).thenReturn(zero);
            when(productRepository.save(zero)).thenReturn(zero);
            when(productMapper.toResponse(zero)).thenReturn(zeroResponse);

            ProductDTO.Response result = productService.handleCreateProduct(request);

            assertEquals(0, result.minStockThreshold());
            assertEquals(ProductStatusEnum.ACTIVE, zero.getStatus());
            verify(inventoryService).initializeForProduct(zero);
            verify(lowStockAlertService).synchronizeForProduct(13L);
        }

        @Test
        @DisplayName("Function05 · UTCID05 – Mapper trả entity được lưu")
        void function05_utcid05_usesMapperResultAsSavedEntityAndResponse() {
            ProductDTO.CreateRequest request = new ProductDTO.CreateRequest("P-01", "Rice", "Food", "bag", "Rice product", 5);
            when(productMapper.toEntity(request)).thenReturn(product);
            when(productRepository.save(product)).thenReturn(product);
            when(productMapper.toResponse(product)).thenReturn(response);

            ProductDTO.Response result = productService.handleCreateProduct(request);

            verify(productMapper).toEntity(same(request));
            verify(productRepository).save(same(product));
            verify(productMapper).toResponse(same(product));
            assertSame(response, result);
        }

        @Test
        @DisplayName("Function05 · UTCID06 – Gọi khởi tạo tồn và cảnh báo đúng một lần")
        void function05_utcid06_initializesInventoryAndSynchronizesAlertExactlyOnceAfterSave() {
            ProductDTO.CreateRequest request = new ProductDTO.CreateRequest("P-12", "Sugar", "Food", "bag", null, 5);
            Product saved = Product.builder().productCode("P-12").productName("Sugar").unit("bag").minStockThreshold(5).build();
            saved.setId(12L);
            when(productMapper.toEntity(request)).thenReturn(product);
            when(productRepository.save(product)).thenReturn(saved);
            when(productMapper.toResponse(saved)).thenReturn(response);

            productService.handleCreateProduct(request);

            InOrder order = inOrder(productRepository, inventoryService, lowStockAlertService);
            order.verify(productRepository).save(product);
            order.verify(inventoryService, times(1)).initializeForProduct(saved);
            order.verify(lowStockAlertService, times(1)).synchronizeForProduct(12L);
            verifyNoMoreInteractions(inventoryService, lowStockAlertService);
        }

        @Test
        @DisplayName("Function06 · UTCID03 – ID null không có bản ghi")
        void function06_utcid03_nullIdWithoutRecordThrowsAndReturnsNoFakeResponse() {
            when(productRepository.findById(isNull())).thenReturn(Optional.empty());

            assertThrows(IdInvalidException.class, () -> productService.handleGetProductById(null));
            verify(productMapper, never()).toResponse(any());
        }

        @Test
        @DisplayName("Function07 · UTCID02 – Keyword null, category trống, status null")
        void function07_utcid02_nullKeywordBlankCategoryNullStatusUseDefaults() {
            when(productRepository.searchProducts(eq(""), isNull(), eq(ProductStatusEnum.ACTIVE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(product)));
            when(productMapper.toResponse(product)).thenReturn(response);

            var result = productService.handleGetAllProducts(1, 10, null, " ", null);

            ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
            verify(productRepository).searchProducts(eq(""), isNull(), eq(ProductStatusEnum.ACTIVE), pageable.capture());
            assertEquals(0, pageable.getValue().getPageNumber());
            assertEquals(10, pageable.getValue().getPageSize());
            assertEquals(Sort.Direction.ASC, pageable.getValue().getSort().getOrderFor("id").getDirection());
            assertEquals(1, result.getResult().size());
        }

        @Test
        @DisplayName("Function07 · UTCID03 – Keyword chỉ có khoảng trắng")
        void function07_utcid03_whitespaceKeywordBecomesEmptyAndCategoryIsTrimmed() {
            when(productRepository.searchProducts(eq(""), eq("Thực phẩm"), eq(ProductStatusEnum.ACTIVE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(product)));
            when(productMapper.toResponse(product)).thenReturn(response);

            var result = productService.handleGetAllProducts(1, 10, "   ", " Thực phẩm ", ProductStatusEnum.ACTIVE);

            assertEquals(1, result.getMeta().getTotal());
            assertEquals(response, result.getResult().get(0));
        }

        @Test
        @DisplayName("Function07 · UTCID04 – Keyword không khớp dữ liệu")
        void function07_utcid04_unknownKeywordReturnsEmptyPage() {
            when(productRepository.searchProducts(eq("KHONG_TON_TAI"), isNull(), eq(ProductStatusEnum.ACTIVE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

            var result = productService.handleGetAllProducts(1, 10, "KHONG_TON_TAI", null, ProductStatusEnum.ACTIVE);

            assertTrue(result.getResult().isEmpty());
            assertEquals(0, result.getMeta().getTotal());
            verify(productMapper, never()).toResponse(any());
        }

        @Test
        @DisplayName("Function07 · UTCID05 – Lọc sản phẩm INACTIVE")
        void function07_utcid05_inactiveStatusIsPassedToRepository() {
            Product inactive = Product.builder().productCode("P-09").productName("Old").unit("bag")
                .status(ProductStatusEnum.INACTIVE).minStockThreshold(1).build();
            inactive.setId(9L);
            ProductDTO.Response inactiveResponse = new ProductDTO.Response(9L, "P-09", "Old", null, "bag", null, ProductStatusEnum.INACTIVE, 1);
            when(productRepository.searchProducts(eq(""), isNull(), eq(ProductStatusEnum.INACTIVE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(inactive)));
            when(productMapper.toResponse(inactive)).thenReturn(inactiveResponse);

            var result = productService.handleGetAllProducts(1, 10, null, null, ProductStatusEnum.INACTIVE);

            assertEquals(1, result.getResult().size());
            assertEquals(ProductStatusEnum.INACTIVE, result.getResult().get(0).status());
        }

        @Test
        @DisplayName("Function07 · UTCID06 – Category không khớp dữ liệu")
        void function07_utcid06_unknownCategoryReturnsEmptyPage() {
            when(productRepository.searchProducts(eq(""), eq("Đồ gia dụng"), eq(ProductStatusEnum.ACTIVE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

            var result = productService.handleGetAllProducts(1, 10, null, "Đồ gia dụng", ProductStatusEnum.ACTIVE);

            assertTrue(result.getResult().isEmpty());
            assertEquals(0, result.getMeta().getTotal());
        }

        @Test
        @DisplayName("Function08 · UTCID04 – Giữ nguyên mã hiện tại")
        void function08_utcid04_keepingCurrentCodeSkipsDuplicateCheck() {
            ProductDTO.UpdateRequest request = new ProductDTO.UpdateRequest(1L, "P-01", "Rice v2", "Food", "bag", null, ProductStatusEnum.ACTIVE, 7);
            when(productRepository.findById(1L)).thenReturn(Optional.of(product));
            when(productMapper.toResponse(product)).thenReturn(response);

            productService.handleUpdateProduct(request);

            verify(productRepository, never()).existsByProductCodeAndIdNot(any(), any());
            verify(productMapper).update(request, product);
            assertEquals("P-01", product.getProductCode());
            verify(lowStockAlertService).synchronizeForProduct(1L);
        }

        @Test
        @DisplayName("Function08 · UTCID05 – Chuẩn hóa mã sản phẩm khi sửa")
        void function08_utcid05_trimsNewProductCodeAndSynchronizesOnce() {
            ProductDTO.UpdateRequest request = new ProductDTO.UpdateRequest(1L, " SKU-A ", "Rice", "Food", "bag", null, ProductStatusEnum.ACTIVE, 5);
            when(productRepository.findById(1L)).thenReturn(Optional.of(product));
            when(productRepository.existsByProductCodeAndIdNot("SKU-A", 1L)).thenReturn(false);
            when(productMapper.toResponse(product)).thenReturn(response);

            productService.handleUpdateProduct(request);

            assertEquals("SKU-A", product.getProductCode());
            verify(lowStockAlertService, times(1)).synchronizeForProduct(1L);
        }

        @Test
        @DisplayName("Function08 · UTCID06 – Sau cập nhật gọi cảnh báo")
        void function08_utcid06_synchronizesAlertAfterMapperUpdate() {
            product.setId(12L);
            ProductDTO.UpdateRequest request = new ProductDTO.UpdateRequest(12L, "P-01", "Rice", "Food", "bag", null, ProductStatusEnum.ACTIVE, 9);
            when(productRepository.findById(12L)).thenReturn(Optional.of(product));
            when(productMapper.toResponse(product)).thenReturn(response);

            productService.handleUpdateProduct(request);

            InOrder order = inOrder(productMapper, lowStockAlertService);
            order.verify(productMapper).update(request, product);
            order.verify(lowStockAlertService).synchronizeForProduct(12L);
        }

        @Test
        @DisplayName("Function09 · UTCID02 – Ngừng sử dụng sản phẩm đã INACTIVE")
        void function09_utcid02_alreadyInactiveProductStaysInactiveWithoutPhysicalDelete() {
            product.setStatus(ProductStatusEnum.INACTIVE);
            when(productRepository.findById(1L)).thenReturn(Optional.of(product));

            productService.handleDeleteProduct(1L);

            assertEquals(ProductStatusEnum.INACTIVE, product.getStatus());
            verify(productRepository, never()).delete(any(Product.class));
            verify(productRepository, never()).deleteById(any());
        }
    }
}
