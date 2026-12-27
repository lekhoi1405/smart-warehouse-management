package com.lekhoi.smart_warehouse.service;

import com.lekhoi.smart_warehouse.domain.dto.SupplierDTO;
import com.lekhoi.smart_warehouse.domain.entity.Supplier;
import com.lekhoi.smart_warehouse.repository.SupplierRepository;
import com.lekhoi.smart_warehouse.service.mapper.SupplierMapper;
import com.lekhoi.smart_warehouse.util.constant.SupplierStatusEnum;
import com.lekhoi.smart_warehouse.util.error.ExceptionCustom.AlreadyExistsException;
import com.lekhoi.smart_warehouse.util.error.ExceptionCustom.IdInvalidException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.when;

/**
 * Unit test cho SupplierService – Function10–14 (Lab 2 / Lab 3, SE113).
 * Quy ước tên: functionXX_utcidYY_moTa → sheet FunctionXX, cột UTCIDYY trong Lab2_Final.xlsx;
 * functionXX_extra_moTa là test bổ sung không thuộc UTC nào.
 */
@DisplayName("SupplierService – Function10–14")
class SupplierServiceTest {

    @Nested
    @DisplayName("Function10–14 · Bộ test gốc (Lab 3)")
    @ExtendWith(MockitoExtension.class)
    class CoreCases {
        @Mock
        private SupplierRepository supplierRepository;
        @Mock private SupplierMapper supplierMapper;
        @InjectMocks
        private SupplierService supplierService;

        private Supplier supplier;
        private SupplierDTO.Response response;

        @BeforeEach
        void setUp() {
            supplier = Supplier.builder().supplierCode("S-01").supplierName("Supplier")
                    .contactName("Contact").phone("123").email("a@example.com").address("Address")
                    .status(SupplierStatusEnum.ACTIVE).build();
            supplier.setId(1L);
            response = new SupplierDTO.Response(1L, "S-01", "Supplier", "Contact", "123", "a@example.com", "Address", SupplierStatusEnum.ACTIVE);
        }

        @Test
        @DisplayName("Function10 · UTCID01 – Tạo nhà cung cấp hợp lệ")
        void function10_utcid01_trimsFieldsAndSetsActiveStatus() {
            SupplierDTO.CreateRequest request = new SupplierDTO.CreateRequest(" S-01 ", " Supplier ", "Contact", "123", "a@example.com", "Address");
            when(supplierMapper.toEntity(request)).thenReturn(supplier);
            when(supplierRepository.save(supplier)).thenReturn(supplier);
            when(supplierMapper.toResponse(supplier)).thenReturn(response);

            assertEquals(response, supplierService.handleCreateSupplier(request));
            assertEquals("S-01", supplier.getSupplierCode());
            assertEquals("Supplier", supplier.getSupplierName());
            assertEquals(SupplierStatusEnum.ACTIVE, supplier.getStatus());
        }

        @Test
        @DisplayName("Function10 · UTCID02 – Mã nhà cung cấp đã tồn tại")
        void function10_utcid02_duplicateCodeThrows() {
            SupplierDTO.CreateRequest request = new SupplierDTO.CreateRequest("S-01", "Supplier", null, null, null, null);
            when(supplierRepository.existsBySupplierCode("S-01")).thenReturn(true);
            assertThrows(AlreadyExistsException.class, () -> supplierService.handleCreateSupplier(request));
            verify(supplierRepository, never()).save(any());
        }

        @Test
        @DisplayName("Function11 · UTCID01 – ID tồn tại")
        void function11_utcid01_returnsMappedSupplier() {
            when(supplierRepository.findById(1L)).thenReturn(Optional.of(supplier));
            when(supplierMapper.toResponse(supplier)).thenReturn(response);
            assertEquals(response, supplierService.handleGetSupplierById(1L));
        }

        @Test
        @DisplayName("Function11 · UTCID02 – ID không tồn tại")
        void function11_utcid02_missingSupplierThrows() {
            when(supplierRepository.findById(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> supplierService.handleGetSupplierById(99L));
        }

        @Test
        @DisplayName("Function12 · UTCID01 – Tìm theo keyword có khoảng trắng và status ACTIVE")
        void function12_utcid01_trimsKeywordAndReturnsPagination() {
            when(supplierRepository.searchSuppliers(eq("supplier"), isNull(), any()))
                    .thenReturn(new PageImpl<>(List.of(supplier)));
            when(supplierMapper.toResponse(supplier)).thenReturn(response);

            var result = supplierService.handleGetAllSuppliers(1, 10, " supplier ", null);

            assertEquals(1, result.getMeta().getTotal());
            assertEquals(response, result.getResult().get(0));
        }

        @Test
        @DisplayName("Function12 · Extra – Từ chối tham số phân trang không hợp lệ (current < 1, pageSize ngoài 1..100)")
        void function12_extra_rejectsInvalidPagination() {
            assertThrows(IllegalArgumentException.class, () -> supplierService.handleGetAllSuppliers(0, 10, null, null));
            assertThrows(IllegalArgumentException.class, () -> supplierService.handleGetAllSuppliers(1, 0, null, null));
            assertThrows(IllegalArgumentException.class, () -> supplierService.handleGetAllSuppliers(1, 101, null, null));
        }

        @Test
        @DisplayName("Function13 · UTCID01 – Cập nhật hợp lệ")
        void function13_utcid01_updatesTrimmedFields() {
            SupplierDTO.UpdateRequest request = new SupplierDTO.UpdateRequest(1L, " S-02 ", " Updated ", "Contact", "123", "a@example.com", "Address", SupplierStatusEnum.ACTIVE);
            when(supplierRepository.findById(1L)).thenReturn(Optional.of(supplier));
            when(supplierRepository.existsBySupplierCodeAndIdNot("S-02", 1L)).thenReturn(false);
            when(supplierMapper.toResponse(supplier)).thenReturn(response);

            assertEquals(response, supplierService.handleUpdateSupplier(request));
            verify(supplierMapper).update(request, supplier);
            assertEquals("S-02", supplier.getSupplierCode());
            assertEquals("Updated", supplier.getSupplierName());
        }

        @Test
        @DisplayName("Function13 · UTCID02 – Không tìm thấy nhà cung cấp")
        void function13_utcid02_missingSupplierThrows() {
            SupplierDTO.UpdateRequest request = new SupplierDTO.UpdateRequest(99L, "S-02", "Updated", null, null, null, null, SupplierStatusEnum.ACTIVE);
            when(supplierRepository.findById(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> supplierService.handleUpdateSupplier(request));
        }

        @Test
        @DisplayName("Function13 · UTCID03 – Nhà cung cấp TERMINATED")
        void function13_utcid03_terminatedSupplierCannotBeChanged() {
            supplier.setStatus(SupplierStatusEnum.TERMINATED);
            SupplierDTO.UpdateRequest request = new SupplierDTO.UpdateRequest(1L, "S-02", "Updated", null, null, null, null, SupplierStatusEnum.ACTIVE);
            when(supplierRepository.findById(1L)).thenReturn(Optional.of(supplier));
            assertThrows(IllegalStateException.class, () -> supplierService.handleUpdateSupplier(request));
            verify(supplierMapper, never()).update(any(), any());
        }

        @Test
        @DisplayName("Function13 · UTCID04 – Mã mới trùng nhà cung cấp khác")
        void function13_utcid04_duplicateCodeThrows() {
            SupplierDTO.UpdateRequest request = new SupplierDTO.UpdateRequest(1L, "S-02", "Updated", null, null, null, null, SupplierStatusEnum.ACTIVE);
            when(supplierRepository.findById(1L)).thenReturn(Optional.of(supplier));
            when(supplierRepository.existsBySupplierCodeAndIdNot("S-02", 1L)).thenReturn(true);
            assertThrows(AlreadyExistsException.class, () -> supplierService.handleUpdateSupplier(request));
        }

        @Test
        @DisplayName("Function14 · UTCID01 – Nhà cung cấp đang hoạt động")
        void function14_utcid01_marksNonTerminatedSupplierInactive() {
            when(supplierRepository.findById(1L)).thenReturn(Optional.of(supplier));
            supplierService.handleDeleteSupplier(1L);
            assertEquals(SupplierStatusEnum.INACTIVE, supplier.getStatus());
        }

        @Test
        @DisplayName("Function14 · UTCID02 – Nhà cung cấp TERMINATED")
        void function14_utcid02_keepsTerminatedStatus() {
            supplier.setStatus(SupplierStatusEnum.TERMINATED);
            when(supplierRepository.findById(1L)).thenReturn(Optional.of(supplier));
            supplierService.handleDeleteSupplier(1L);
            assertEquals(SupplierStatusEnum.TERMINATED, supplier.getStatus());
        }

        @Test
        @DisplayName("Function14 · UTCID03 – Không tìm thấy nhà cung cấp")
        void function14_utcid03_missingSupplierThrows() {
            when(supplierRepository.findById(99L)).thenReturn(Optional.empty());
            assertThrows(IdInvalidException.class, () -> supplierService.handleDeleteSupplier(99L));
        }
    }

    @Nested
    @DisplayName("Function10, Function12–13 · Bộ test bổ sung (Lab 4)")
    @ExtendWith(MockitoExtension.class)
    class AdditionalCases {
        private static ValidatorFactory validatorFactory;
        private static Validator validator;

        @Mock private SupplierRepository supplierRepository;
        @Mock private SupplierMapper supplierMapper;
        @InjectMocks private SupplierService supplierService;

        private Supplier supplier;
        private SupplierDTO.Response response;

        @BeforeAll
        static void initValidator() {
            validatorFactory = Validation.buildDefaultValidatorFactory();
            validator = validatorFactory.getValidator();
        }

        @AfterAll
        static void closeValidator() {
            validatorFactory.close();
        }

        @BeforeEach
        void setUp() {
            supplier = Supplier.builder().supplierCode("S-01").supplierName("Supplier")
                .status(SupplierStatusEnum.ACTIVE).build();
            supplier.setId(1L);
            response = new SupplierDTO.Response(1L, "S-01", "Supplier", null, null, null, null, SupplierStatusEnum.ACTIVE);
        }

        private Set<String> violatedFields(Object request) {
            return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
        }

        @Test
        @DisplayName("Function10 · UTCID03 – Mã và tên có khoảng trắng")
        void function10_utcid03_trimsCodeAndNameAndChecksUniquenessAfterTrim() {
            SupplierDTO.CreateRequest request = new SupplierDTO.CreateRequest(" SUP-02 ", " Nhà cung cấp B ", null, null, null, null);
            when(supplierRepository.existsBySupplierCode("SUP-02")).thenReturn(false);
            when(supplierMapper.toEntity(request)).thenReturn(supplier);
            when(supplierRepository.save(supplier)).thenReturn(supplier);
            when(supplierMapper.toResponse(supplier)).thenReturn(response);

            supplierService.handleCreateSupplier(request);

            verify(supplierRepository).existsBySupplierCode("SUP-02");
            assertEquals("SUP-02", supplier.getSupplierCode());
            assertEquals("Nhà cung cấp B", supplier.getSupplierName());
            assertEquals(SupplierStatusEnum.ACTIVE, supplier.getStatus());
        }

        @Test
        @DisplayName("Function10 · UTCID04 – Các trường liên hệ tùy chọn có dữ liệu")
        void function10_utcid04_keepsOptionalContactFieldsFromMapper() {
            SupplierDTO.CreateRequest request = new SupplierDTO.CreateRequest("SUP-03", "Công ty C", "Nguyễn Văn A",
                "0909123456", "contact@c.vn", "12 Lê Lợi, Q1");
            Supplier mapped = Supplier.builder().supplierCode("SUP-03").supplierName("Công ty C")
                .contactName("Nguyễn Văn A").phone("0909123456").email("contact@c.vn").address("12 Lê Lợi, Q1").build();
            mapped.setId(3L);
            when(supplierMapper.toEntity(request)).thenReturn(mapped);
            when(supplierRepository.save(mapped)).thenReturn(mapped);
            when(supplierMapper.toResponse(mapped)).thenReturn(response);

            supplierService.handleCreateSupplier(request);

            verify(supplierMapper).toEntity(same(request));
            assertEquals("Nguyễn Văn A", mapped.getContactName());
            assertEquals("0909123456", mapped.getPhone());
            assertEquals("contact@c.vn", mapped.getEmail());
            assertEquals("12 Lê Lợi, Q1", mapped.getAddress());
        }

        @Test
        @DisplayName("Function10 · UTCID05 – Tên/mã trống theo annotation DTO")
        void function10_utcid05_blankCodeAndNameViolateDtoValidation() {
            SupplierDTO.CreateRequest request = new SupplierDTO.CreateRequest("   ", "", null, null, null, null);

            Set<String> fields = violatedFields(request);

            assertTrue(fields.contains("supplierCode"));
            assertTrue(fields.contains("supplierName"));
        }

        @Test
        @DisplayName("Function10 · UTCID06 – Email sai định dạng theo annotation DTO")
        void function10_utcid06_malformedEmailViolatesDtoValidation() {
            SupplierDTO.CreateRequest request = new SupplierDTO.CreateRequest("SUP-04", "Công ty D", null, null, "abc@", null);

            Set<String> fields = violatedFields(request);

            assertEquals(Set.of("email"), fields);
        }

        @Test
        @DisplayName("Function12 · UTCID02 – Keyword null, status null")
        void function12_utcid02_nullKeywordAndNullStatusArePassedAsEmptyAndNull() {
            when(supplierRepository.searchSuppliers(eq(""), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(supplier)));
            when(supplierMapper.toResponse(supplier)).thenReturn(response);

            var result = supplierService.handleGetAllSuppliers(1, 10, null, null);

            assertEquals(1, result.getResult().size());
            verify(supplierRepository).searchSuppliers(eq(""), isNull(), any(Pageable.class));
        }

        @Test
        @DisplayName("Function12 · UTCID03 – Keyword chỉ có khoảng trắng")
        void function12_utcid03_whitespaceKeywordBecomesEmpty() {
            when(supplierRepository.searchSuppliers(eq(""), eq(SupplierStatusEnum.ACTIVE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(supplier)));
            when(supplierMapper.toResponse(supplier)).thenReturn(response);

            var result = supplierService.handleGetAllSuppliers(1, 10, "   ", SupplierStatusEnum.ACTIVE);

            assertEquals(1, result.getMeta().getTotal());
        }

        @Test
        @DisplayName("Function12 · UTCID04 – Lọc nhà cung cấp INACTIVE")
        void function12_utcid04_inactiveStatusFilterIsPassedToRepository() {
            supplier.setStatus(SupplierStatusEnum.INACTIVE);
            SupplierDTO.Response inactiveResponse = new SupplierDTO.Response(1L, "S-01", "Supplier", null, null, null, null, SupplierStatusEnum.INACTIVE);
            when(supplierRepository.searchSuppliers(eq(""), eq(SupplierStatusEnum.INACTIVE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(supplier)));
            when(supplierMapper.toResponse(supplier)).thenReturn(inactiveResponse);

            var result = supplierService.handleGetAllSuppliers(1, 10, null, SupplierStatusEnum.INACTIVE);

            assertEquals(SupplierStatusEnum.INACTIVE, result.getResult().get(0).status());
        }

        @Test
        @DisplayName("Function12 · UTCID05 – Keyword không tồn tại")
        void function12_utcid05_unknownKeywordReturnsEmptyPage() {
            when(supplierRepository.searchSuppliers(eq("SUPPLIER_NOT_FOUND"), eq(SupplierStatusEnum.ACTIVE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

            var result = supplierService.handleGetAllSuppliers(1, 10, "SUPPLIER_NOT_FOUND", SupplierStatusEnum.ACTIVE);

            assertTrue(result.getResult().isEmpty());
            assertEquals(0, result.getMeta().getTotal());
        }

        @Test
        @DisplayName("Function13 · UTCID05 – Giữ nguyên mã hiện tại")
        void function13_utcid05_keepingCurrentCodeUpdatesSuccessfully() {
            SupplierDTO.UpdateRequest request = new SupplierDTO.UpdateRequest(1L, "S-01", "Supplier mới", null, null, null, null, SupplierStatusEnum.ACTIVE);
            when(supplierRepository.findById(1L)).thenReturn(Optional.of(supplier));
            when(supplierRepository.existsBySupplierCodeAndIdNot("S-01", 1L)).thenReturn(false);
            when(supplierMapper.toResponse(supplier)).thenReturn(response);

            assertEquals(response, supplierService.handleUpdateSupplier(request));
            verify(supplierMapper).update(request, supplier);
            assertEquals("S-01", supplier.getSupplierCode());
            assertEquals("Supplier mới", supplier.getSupplierName());
        }

        @Test
        @DisplayName("Function13 · UTCID06 – Trim mã và tên")
        void function13_utcid06_trimsCodeAndNameOnUpdate() {
            SupplierDTO.UpdateRequest request = new SupplierDTO.UpdateRequest(1L, " SUP-X ", " Công ty X ", null, null, null, null, SupplierStatusEnum.ACTIVE);
            when(supplierRepository.findById(1L)).thenReturn(Optional.of(supplier));
            when(supplierRepository.existsBySupplierCodeAndIdNot("SUP-X", 1L)).thenReturn(false);
            when(supplierMapper.toResponse(supplier)).thenReturn(response);

            supplierService.handleUpdateSupplier(request);

            assertEquals("SUP-X", supplier.getSupplierCode());
            assertEquals("Công ty X", supplier.getSupplierName());
        }
    }
}
