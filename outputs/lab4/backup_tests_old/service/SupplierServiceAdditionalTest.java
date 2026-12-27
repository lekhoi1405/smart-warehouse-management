package com.lekhoi.smart_warehouse.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.lekhoi.smart_warehouse.domain.dto.SupplierDTO;
import com.lekhoi.smart_warehouse.domain.entity.Supplier;
import com.lekhoi.smart_warehouse.repository.SupplierRepository;
import com.lekhoi.smart_warehouse.service.mapper.SupplierMapper;
import com.lekhoi.smart_warehouse.util.constant.SupplierStatusEnum;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 * Lab 3/4 - Unit test bổ sung cho SupplierService (Function10, Function12, Function13).
 * UTCID05/06 của Function10 kiểm tra ràng buộc Bean Validation trên DTO (@NotBlank, @Email)
 * vì service không tự kiểm tra các ràng buộc này.
 */
@ExtendWith(MockitoExtension.class)
class SupplierServiceAdditionalTest {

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

    // ===== FUNCTION 10: handleCreateSupplier =====

    @Test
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
    void function10_utcid05_blankCodeAndNameViolateDtoValidation() {
        SupplierDTO.CreateRequest request = new SupplierDTO.CreateRequest("   ", "", null, null, null, null);

        Set<String> fields = violatedFields(request);

        assertTrue(fields.contains("supplierCode"));
        assertTrue(fields.contains("supplierName"));
    }

    @Test
    void function10_utcid06_malformedEmailViolatesDtoValidation() {
        SupplierDTO.CreateRequest request = new SupplierDTO.CreateRequest("SUP-04", "Công ty D", null, null, "abc@", null);

        Set<String> fields = violatedFields(request);

        assertEquals(Set.of("email"), fields);
    }

    // ===== FUNCTION 12: handleGetAllSuppliers =====

    @Test
    void function12_utcid02_nullKeywordAndNullStatusArePassedAsEmptyAndNull() {
        when(supplierRepository.searchSuppliers(eq(""), isNull(), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(supplier)));
        when(supplierMapper.toResponse(supplier)).thenReturn(response);

        var result = supplierService.handleGetAllSuppliers(1, 10, null, null);

        assertEquals(1, result.getResult().size());
        verify(supplierRepository).searchSuppliers(eq(""), isNull(), any(Pageable.class));
    }

    @Test
    void function12_utcid03_whitespaceKeywordBecomesEmpty() {
        when(supplierRepository.searchSuppliers(eq(""), eq(SupplierStatusEnum.ACTIVE), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(supplier)));
        when(supplierMapper.toResponse(supplier)).thenReturn(response);

        var result = supplierService.handleGetAllSuppliers(1, 10, "   ", SupplierStatusEnum.ACTIVE);

        assertEquals(1, result.getMeta().getTotal());
    }

    @Test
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
    void function12_utcid05_unknownKeywordReturnsEmptyPage() {
        when(supplierRepository.searchSuppliers(eq("SUPPLIER_NOT_FOUND"), eq(SupplierStatusEnum.ACTIVE), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of()));

        var result = supplierService.handleGetAllSuppliers(1, 10, "SUPPLIER_NOT_FOUND", SupplierStatusEnum.ACTIVE);

        assertTrue(result.getResult().isEmpty());
        assertEquals(0, result.getMeta().getTotal());
    }

    // ===== FUNCTION 13: handleUpdateSupplier =====

    @Test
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
