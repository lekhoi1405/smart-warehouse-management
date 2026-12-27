package com.lekhoi.smart_warehouse.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;

@ExtendWith(MockitoExtension.class)
class RemainingStatisticsAndReportTests {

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

    // Function40: StatisticsService.handleGetClosingStock
    @Test
    void function40_calculatesMonthlyClosingBalanceAndExcludesLaterMovements() {
        Product p = product(1, "SP-01", Instant.parse("2024-01-01T00:00:00Z"));
        InventoryTransaction july = importTx(p, 0, 12, Instant.parse("2025-07-12T03:00:00Z"), 1);
        InventoryTransaction august = importTx(p, 12, 15, Instant.parse("2025-08-12T03:00:00Z"), 2);
        stubValidHistory(p, 15, List.of(july, august));

        StatisticsDTO.ClosingStockResponse result = newStatisticsService()
            .handleGetClosingStock(StockPeriodEnum.MONTH, 2025, 7);

        assertEquals(LocalDate.of(2025, 7, 31), result.periodEnd());
        assertEquals(12, result.rows().get(0).closingQuantity());
        assertEquals("SP-01", result.rows().get(0).productCode());
    }

    @Test
    void function40_calculatesClosingBalanceFromNonZeroOpeningStock() {
        Product p = product(1, "SP-A", Instant.parse("2024-01-01T00:00:00Z"));
        InventoryTransaction imported = importTx(p, 10, 15, Instant.parse("2025-09-10T03:00:00Z"), 1);
        InventoryTransaction exported = importTx(p, 15, 12, Instant.parse("2025-09-20T03:00:00Z"), 2);
        exported.setTransactionType(InventoryTransactionTypeEnum.EXPORT);
        exported.getDocumentDetail().getDocument().setDocumentType(StockDocumentTypeEnum.EXPORT);
        exported.setQuantityChange(-3);
        stubValidHistory(p, 12, List.of(imported, exported));

        var result = newStatisticsService().handleGetClosingStock(StockPeriodEnum.MONTH, 2025, 9);

        assertEquals(12, result.rows().get(0).closingQuantity());
    }

    @Test
    void function40_calculatesYearlyClosingBalance() {
        Product p = product(1, "SP-01", Instant.parse("2024-01-01T00:00:00Z"));
        InventoryTransaction in2025 = importTx(p, 0, 12, Instant.parse("2025-09-12T03:00:00Z"), 1);
        InventoryTransaction in2026 = importTx(p, 12, 15, Instant.parse("2026-02-12T03:00:00Z"), 2);
        stubValidHistory(p, 15, List.of(in2025, in2026));

        var result = newStatisticsService().handleGetClosingStock(StockPeriodEnum.YEAR, 2025, null);
        assertEquals(LocalDate.of(2025, 12, 31), result.periodEnd());
        assertEquals(12, result.rows().get(0).closingQuantity());
    }

    @Test
    void function40_excludesProductsCreatedAfterPeriodCutoff() {
        Product p = product(1, "SP-NEW", Instant.parse("2025-09-01T00:00:00Z"));
        stubValidHistory(p, 0, List.of());
        var result = newStatisticsService().handleGetClosingStock(StockPeriodEnum.MONTH, 2025, 8);
        assertTrue(result.rows().isEmpty());
    }

    @Test
    void function40_rejectsFuturePeriodBeforeReadingRepositories() {
        assertThrows(IllegalArgumentException.class,
            () -> newStatisticsService().handleGetClosingStock(StockPeriodEnum.YEAR, 2099, null));
        verifyNoInteractions(inventoryRepository, productRepository, transactionRepository);
    }

    @Test
    void function40_rejectsMonthOutsideRange() {
        assertThrows(IllegalArgumentException.class,
            () -> newStatisticsService().handleGetClosingStock(StockPeriodEnum.MONTH, 2025, 13));
        verifyNoInteractions(inventoryRepository, productRepository, transactionRepository);
    }

    @Test
    void function40_rejectsMonthForYearlyReport() {
        assertThrows(IllegalArgumentException.class,
            () -> newStatisticsService().handleGetClosingStock(StockPeriodEnum.YEAR, 2025, 1));
        verifyNoInteractions(inventoryRepository, productRepository, transactionRepository);
    }

    @Test
    void function40_rejectsNegativeCurrentInventory() {
        Product p = product(1, "SP-01", Instant.parse("2024-01-01T00:00:00Z"));
        when(inventoryRepository.findAllWithProductForReport()).thenReturn(List.of(inventory(p, -1)));
        when(productRepository.count()).thenReturn(1L);
        assertThrows(IllegalStateException.class,
            () -> newStatisticsService().handleGetClosingStock(StockPeriodEnum.MONTH, 2025, 7));
    }

    @Test
    void function40_rejectsInconsistentTransactionHistory() {
        Product p = product(1, "SP-01", Instant.parse("2024-01-01T00:00:00Z"));
        InventoryTransaction inconsistent = importTx(p, 0, 10, Instant.parse("2025-07-12T03:00:00Z"), 1);
        inconsistent.setQuantityChange(9);
        stubValidHistory(p, 10, List.of(inconsistent));
        assertThrows(IllegalStateException.class,
            () -> newStatisticsService().handleGetClosingStock(StockPeriodEnum.MONTH, 2025, 7));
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

    // Function41: ReportService.handleExportMovements
    @Test
    void function41_exportsMovementReportAsCsv() {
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
    void function41_exportsMovementReportAsValidJson() throws Exception {
        when(statisticsService.handleGetMovements(any(), any(), any())).thenReturn(movementResponse());
        ReportService service = new ReportService(statisticsService, mapper());
        ReportService.ReportFile file = service.handleExportMovements(
            StatisticsGroupEnum.DAY, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 2), ReportFormatEnum.JSON);
        assertTrue(file.fileName().endsWith(".json"));
        assertEquals(MediaType.APPLICATION_JSON, file.contentType());
        assertTrue(mapper().readTree(file.content()).has("totalImported"));
    }

    @Test
    void function41_rejectsNullFormat() {
        when(statisticsService.handleGetMovements(any(), any(), any())).thenReturn(movementResponse());
        ReportService service = new ReportService(statisticsService, mapper());
        assertThrows(IllegalArgumentException.class, () -> service.handleExportMovements(
            StatisticsGroupEnum.DAY, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 2), null));
    }

    @Test
    void function41_propagatesInvalidDateRangeFromStatisticsService() {
        when(statisticsService.handleGetMovements(any(), any(), any()))
            .thenThrow(new IllegalArgumentException("Invalid movement statistics period"));
        ReportService service = new ReportService(statisticsService, mapper());
        assertThrows(IllegalArgumentException.class, () -> service.handleExportMovements(
            StatisticsGroupEnum.DAY, LocalDate.of(2025, 2, 2), LocalDate.of(2025, 1, 1), ReportFormatEnum.CSV));
    }

    @Test
    void function41_propagatesStatisticsServiceFailure() {
        when(statisticsService.handleGetMovements(any(), any(), any()))
            .thenThrow(new IllegalStateException("statistics failed"));
        ReportService service = new ReportService(statisticsService, mapper());
        assertThrows(IllegalStateException.class, () -> service.handleExportMovements(
            StatisticsGroupEnum.DAY, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 2), ReportFormatEnum.CSV));
    }

    // Function42: ReportService.handleExportClosingStock
    @Test
    void function42_exportsClosingStockAsCsv() {
        when(statisticsService.handleGetClosingStock(StockPeriodEnum.MONTH, 2025, 1)).thenReturn(closingResponse());
        ReportService service = new ReportService(statisticsService, mapper());
        ReportService.ReportFile file = service.handleExportClosingStock(StockPeriodEnum.MONTH, 2025, 1, ReportFormatEnum.CSV);
        String csv = new String(file.content(), StandardCharsets.UTF_8);
        assertTrue(file.fileName().endsWith(".csv"));
        assertTrue(csv.contains("productId,productCode,productName,unit,closingQuantity"));
        assertTrue(csv.contains("1,\"SP-01\",\"Product 1\",\"pcs\",12"));
    }

    @Test
    void function42_exportsClosingStockAsValidJson() throws Exception {
        when(statisticsService.handleGetClosingStock(any(), anyInt(), any())).thenReturn(closingResponse());
        ReportService service = new ReportService(statisticsService, mapper());
        ReportService.ReportFile file = service.handleExportClosingStock(StockPeriodEnum.MONTH, 2025, 1, ReportFormatEnum.JSON);
        assertTrue(file.fileName().endsWith(".json"));
        assertTrue(mapper().readTree(file.content()).has("rows"));
    }

    @Test
    void function42_rejectsNullFormat() {
        when(statisticsService.handleGetClosingStock(any(), anyInt(), any())).thenReturn(closingResponse());
        ReportService service = new ReportService(statisticsService, mapper());
        assertThrows(IllegalArgumentException.class,
            () -> service.handleExportClosingStock(StockPeriodEnum.MONTH, 2025, 1, null));
    }

    @Test
    void function42_propagatesInvalidPeriodFromStatisticsService() {
        when(statisticsService.handleGetClosingStock(any(), anyInt(), any()))
            .thenThrow(new IllegalArgumentException("Invalid closing stock period"));
        ReportService service = new ReportService(statisticsService, mapper());
        assertThrows(IllegalArgumentException.class,
            () -> service.handleExportClosingStock(StockPeriodEnum.MONTH, 2025, 13, ReportFormatEnum.CSV));
    }

    @Test
    void function42_wrapsJsonSerializationFailure() throws Exception {
        ObjectMapper failingMapper = mock(ObjectMapper.class);
        when(statisticsService.handleGetClosingStock(any(), anyInt(), any())).thenReturn(closingResponse());
        when(failingMapper.writeValueAsBytes(any())).thenThrow(new JsonProcessingException("cannot serialize") {});
        ReportService service = new ReportService(statisticsService, failingMapper);
        RuntimeException ex = assertThrows(RuntimeException.class,
            () -> service.handleExportClosingStock(StockPeriodEnum.MONTH, 2025, 1, ReportFormatEnum.JSON));
        assertTrue(ex.getMessage().contains("Report file generation failed"));
    }
}
