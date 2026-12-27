package com.lekhoi.smart_warehouse.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lekhoi.smart_warehouse.domain.dto.StatisticsDTO;
import com.lekhoi.smart_warehouse.domain.entity.Inventory;
import com.lekhoi.smart_warehouse.domain.entity.InventoryTransaction;
import com.lekhoi.smart_warehouse.domain.entity.Product;
import com.lekhoi.smart_warehouse.domain.entity.StockDocument;
import com.lekhoi.smart_warehouse.domain.entity.StockDocumentDetail;
import com.lekhoi.smart_warehouse.repository.InventoryRepository;
import com.lekhoi.smart_warehouse.repository.InventoryTransactionRepository;
import com.lekhoi.smart_warehouse.repository.ProductRepository;
import com.lekhoi.smart_warehouse.util.constant.InventoryTransactionTypeEnum;
import com.lekhoi.smart_warehouse.util.constant.ReportFormatEnum;
import com.lekhoi.smart_warehouse.util.constant.StatisticsGroupEnum;
import com.lekhoi.smart_warehouse.util.constant.StockDocumentStatusEnum;
import com.lekhoi.smart_warehouse.util.constant.StockDocumentTypeEnum;
import com.lekhoi.smart_warehouse.util.constant.StockPeriodEnum;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit test cho ReportService – Function41–42 (Lab 2 / Lab 3, SE113).
 * Quy ước tên: functionXX_utcidYY_moTa → sheet FunctionXX, cột UTCIDYY trong Lab2_Final.xlsx;
 * functionXX_extra_moTa là test bổ sung không thuộc UTC nào.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ReportService – Function41–42")
class ReportServiceTest {
    @Mock InventoryTransactionRepository transactionRepository;
    @Mock InventoryRepository inventoryRepository;
    @Mock ProductRepository productRepository;
    @Mock StatisticsService statisticsService;

    private Product product(long id, String code, Instant createdAt) {
        Product p = new Product();
        p.setId(id);
        p.setProductCode(code);
        p.setProductName("Product " + code);
        p.setUnit("pcs");
        p.setCreatedAt(createdAt);
        return p;
    }

    private Inventory inventory(Product p, int quantity) {
        Inventory i = new Inventory();
        i.setProduct(p);
        i.setQuantityOnHand(quantity);
        return i;
    }

    private InventoryTransaction importTx(Product p, int before, int after, Instant at, long id) {
        StockDocument doc = new StockDocument();
        doc.setId(id + 1000);
        doc.setDocumentType(StockDocumentTypeEnum.IMPORT);
        doc.setStatus(StockDocumentStatusEnum.COMPLETED);
        StockDocumentDetail detail = new StockDocumentDetail();
        detail.setId(id + 2000);
        detail.setProduct(p);
        detail.setDocument(doc);
        InventoryTransaction tx = new InventoryTransaction();
        tx.setId(id);
        tx.setProduct(p);
        tx.setDocumentDetail(detail);
        tx.setTransactionType(InventoryTransactionTypeEnum.IMPORT);
        tx.setQuantityBefore(before);
        tx.setQuantityAfter(after);
        tx.setQuantityChange(after - before);
        tx.setCreatedAt(at);
        return tx;
    }

    private StatisticsService newStatisticsService() {
        return new StatisticsService(transactionRepository, inventoryRepository, productRepository);
    }

    private ObjectMapper mapper() {
        return new ObjectMapper().findAndRegisterModules();
    }

    private void stubValidHistory(Product p, int currentQuantity, List<InventoryTransaction> transactions) {
        when(inventoryRepository.findAllWithProductForReport()).thenReturn(List.of(inventory(p, currentQuantity)));
        when(productRepository.count()).thenReturn(1L);
        when(transactionRepository.findAllOrderedForReport()).thenReturn(transactions);
    }

    private StatisticsDTO.MovementResponse movementResponse() {
        return new StatisticsDTO.MovementResponse(
            StatisticsGroupEnum.DAY,
            LocalDate.of(2025, 1, 1),
            LocalDate.of(2025, 1, 2),
            10,
            4,
            List.of(new StatisticsDTO.MovementRow("2025-01-01", 10, 4))
        );
    }

    private StatisticsDTO.ClosingStockResponse closingResponse() {
        return new StatisticsDTO.ClosingStockResponse(
            StockPeriodEnum.MONTH,
            2025,
            1,
            LocalDate.of(2025, 1, 31),
            List.of(new StatisticsDTO.ClosingStockRow(1L, "SP-01", "Product 1", "pcs", 12))
        );
    }

    @Test
    @DisplayName("Function41 · UTCID01 – Xuất CSV hợp lệ")
    void function41_utcid01_exportsMovementReportAsCsv() {
        when(statisticsService.handleGetMovements(StatisticsGroupEnum.DAY,
            LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 2))).thenReturn(movementResponse());
        ReportService service = new ReportService(statisticsService, mapper());

        ReportService.ReportFile file = service.handleExportMovements(
            StatisticsGroupEnum.DAY, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 2), ReportFormatEnum.CSV);
        String csv = new String(file.content(), StandardCharsets.UTF_8);
        assertTrue(file.fileName().endsWith(".csv"));
        assertTrue(file.contentType().toString().startsWith("text/csv"));
        assertTrue(csv.contains("period,imported,exported"));
        assertTrue(csv.contains("TOTAL,10,4"));
    }

    @Test
    @DisplayName("Function41 · UTCID02 – Xuất JSON hợp lệ")
    void function41_utcid02_exportsMovementReportAsValidJson() throws Exception {
        when(statisticsService.handleGetMovements(any(), any(), any())).thenReturn(movementResponse());
        ReportService service = new ReportService(statisticsService, mapper());
        ReportService.ReportFile file = service.handleExportMovements(
            StatisticsGroupEnum.DAY, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 2), ReportFormatEnum.JSON);
        assertTrue(file.fileName().endsWith(".json"));
        assertEquals(MediaType.APPLICATION_JSON, file.contentType());
        assertTrue(mapper().readTree(file.content()).has("totalImported"));
    }

    @Test
    @DisplayName("Function41 · UTCID03 – Format null")
    void function41_utcid03_rejectsNullFormat() {
        when(statisticsService.handleGetMovements(any(), any(), any())).thenReturn(movementResponse());
        ReportService service = new ReportService(statisticsService, mapper());
        assertThrows(IllegalArgumentException.class, () -> service.handleExportMovements(
            StatisticsGroupEnum.DAY, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 2), null));
    }

    @Test
    @DisplayName("Function41 · UTCID04 – Khoảng thời gian không hợp lệ")
    void function41_utcid04_propagatesInvalidDateRangeFromStatisticsService() {
        when(statisticsService.handleGetMovements(any(), any(), any()))
            .thenThrow(new IllegalArgumentException("Invalid movement statistics period"));
        ReportService service = new ReportService(statisticsService, mapper());
        assertThrows(IllegalArgumentException.class, () -> service.handleExportMovements(
            StatisticsGroupEnum.DAY, LocalDate.of(2025, 2, 2), LocalDate.of(2025, 1, 1), ReportFormatEnum.CSV));
    }

    @Test
    @DisplayName("Function41 · UTCID05 – StatisticsService ném lỗi")
    void function41_utcid05_propagatesStatisticsServiceFailure() {
        when(statisticsService.handleGetMovements(any(), any(), any()))
            .thenThrow(new IllegalStateException("statistics failed"));
        ReportService service = new ReportService(statisticsService, mapper());
        assertThrows(IllegalStateException.class, () -> service.handleExportMovements(
            StatisticsGroupEnum.DAY, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 2), ReportFormatEnum.CSV));
    }

    @Test
    @DisplayName("Function42 · UTCID01 – Xuất CSV tồn cuối kỳ")
    void function42_utcid01_exportsClosingStockAsCsv() {
        when(statisticsService.handleGetClosingStock(StockPeriodEnum.MONTH, 2025, 1)).thenReturn(closingResponse());
        ReportService service = new ReportService(statisticsService, mapper());
        ReportService.ReportFile file = service.handleExportClosingStock(StockPeriodEnum.MONTH, 2025, 1, ReportFormatEnum.CSV);
        String csv = new String(file.content(), StandardCharsets.UTF_8);
        assertTrue(file.fileName().endsWith(".csv"));
        assertTrue(csv.contains("productId,productCode,productName,unit,closingQuantity"));
        assertTrue(csv.contains("1,\"SP-01\",\"Product 1\",\"pcs\",12"));
    }

    @Test
    @DisplayName("Function42 · UTCID02 – Xuất JSON tồn cuối kỳ")
    void function42_utcid02_exportsClosingStockAsValidJson() throws Exception {
        when(statisticsService.handleGetClosingStock(any(), anyInt(), any())).thenReturn(closingResponse());
        ReportService service = new ReportService(statisticsService, mapper());
        ReportService.ReportFile file = service.handleExportClosingStock(StockPeriodEnum.MONTH, 2025, 1, ReportFormatEnum.JSON);
        assertTrue(file.fileName().endsWith(".json"));
        assertTrue(mapper().readTree(file.content()).has("rows"));
    }

    @Test
    @DisplayName("Function42 · UTCID03 – Format null")
    void function42_utcid03_rejectsNullFormat() {
        when(statisticsService.handleGetClosingStock(any(), anyInt(), any())).thenReturn(closingResponse());
        ReportService service = new ReportService(statisticsService, mapper());
        assertThrows(IllegalArgumentException.class,
            () -> service.handleExportClosingStock(StockPeriodEnum.MONTH, 2025, 1, null));
    }

    @Test
    @DisplayName("Function42 · UTCID04 – Kỳ thống kê không hợp lệ")
    void function42_utcid04_propagatesInvalidPeriodFromStatisticsService() {
        when(statisticsService.handleGetClosingStock(any(), anyInt(), any()))
            .thenThrow(new IllegalArgumentException("Invalid closing stock period"));
        ReportService service = new ReportService(statisticsService, mapper());
        assertThrows(IllegalArgumentException.class,
            () -> service.handleExportClosingStock(StockPeriodEnum.MONTH, 2025, 13, ReportFormatEnum.CSV));
    }

    @Test
    @DisplayName("Function42 · UTCID05 – Lỗi tạo JSON")
    void function42_utcid05_wrapsJsonSerializationFailure() throws Exception {
        ObjectMapper failingMapper = mock(ObjectMapper.class);
        when(statisticsService.handleGetClosingStock(any(), anyInt(), any())).thenReturn(closingResponse());
        when(failingMapper.writeValueAsBytes(any())).thenThrow(new JsonProcessingException("cannot serialize") {});
        ReportService service = new ReportService(statisticsService, failingMapper);
        RuntimeException ex = assertThrows(RuntimeException.class,
            () -> service.handleExportClosingStock(StockPeriodEnum.MONTH, 2025, 1, ReportFormatEnum.JSON));
        assertTrue(ex.getMessage().contains("Report file generation failed"));
    }
}
