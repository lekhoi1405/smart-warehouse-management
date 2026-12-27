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
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit test cho StatisticsService – Function04, Function40 (Lab 2 / Lab 3, SE113).
 * Quy ước tên: functionXX_utcidYY_moTa → sheet FunctionXX, cột UTCIDYY trong Lab2_Final.xlsx;
 * functionXX_extra_moTa là test bổ sung không thuộc UTC nào.
 */
@DisplayName("StatisticsService – Function04, Function40")
class StatisticsServiceTest {

    @Nested
    @DisplayName("Function04 · Thống kê nhập – xuất")
    @ExtendWith(MockitoExtension.class)
    class MovementCases {
        @Mock private InventoryTransactionRepository transactionRepository;
        @Mock private InventoryRepository inventoryRepository;
        @Mock private ProductRepository productRepository;
        @InjectMocks private StatisticsService statisticsService;

        private InventoryTransaction movement(InventoryTransactionTypeEnum type, int change, Instant createdAt) {
            InventoryTransaction transaction = new InventoryTransaction();
            transaction.setId(1L);
            transaction.setTransactionType(type);
            transaction.setQuantityChange(change);
            transaction.setCreatedAt(createdAt);
            return transaction;
        }

        @Test
        @DisplayName("Function04 · UTCID01 – Tổng hợp theo ngày")
        void function04_utcid01_groupsByDayAndTotalsImportsExports() {
            LocalDate day = LocalDate.of(2025, 3, 1);
            Instant createdAt = day.atTime(10, 0).atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant();
            when(transactionRepository.findConfirmedMovementsForReport(any(), any(), any(), any(), any())).thenReturn(List.of(
                movement(InventoryTransactionTypeEnum.IMPORT, 5, createdAt),
                movement(InventoryTransactionTypeEnum.EXPORT, -2, createdAt)));

            var result = statisticsService.handleGetMovements(StatisticsGroupEnum.DAY, day, day.plusDays(1));

            assertEquals(5, result.totalImported());
            assertEquals(2, result.totalExported());
            assertEquals("2025-03-01", result.rows().get(0).period());
            assertEquals(5, result.rows().get(0).imported());
            assertEquals(2, result.rows().get(0).exported());
        }

        @Test
        @DisplayName("Function04 · UTCID02 – Tổng hợp theo tháng")
        void function04_utcid02_groupsDatesByMonth() {
            Instant first = Instant.parse("2025-03-01T03:00:00Z");
            Instant second = Instant.parse("2025-03-20T03:00:00Z");
            when(transactionRepository.findConfirmedMovementsForReport(any(), any(), any(), any(), any())).thenReturn(List.of(
                movement(InventoryTransactionTypeEnum.IMPORT, 4, first),
                movement(InventoryTransactionTypeEnum.IMPORT, 6, second)));

            var result = statisticsService.handleGetMovements(StatisticsGroupEnum.MONTH,
                LocalDate.of(2025, 3, 1), LocalDate.of(2025, 3, 31));

            assertEquals(1, result.rows().size());
            assertEquals("2025-03", result.rows().get(0).period());
            assertEquals(10, result.totalImported());
        }

        @Test
        @DisplayName("Function04 · UTCID03 – Tổng hợp theo năm")
        void function04_utcid03_groupsMonthsByYear() {
            when(transactionRepository.findConfirmedMovementsForReport(any(), any(), any(), any(), any())).thenReturn(List.of(
                movement(InventoryTransactionTypeEnum.EXPORT, -3, Instant.parse("2025-01-15T03:00:00Z")),
                movement(InventoryTransactionTypeEnum.EXPORT, -7, Instant.parse("2025-11-15T03:00:00Z"))));

            var result = statisticsService.handleGetMovements(StatisticsGroupEnum.YEAR,
                LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31));

            assertEquals(1, result.rows().size());
            assertEquals("2025", result.rows().get(0).period());
            assertEquals(10, result.totalExported());
        }

        @Test
        @DisplayName("Function04 · UTCID04 – Khoảng ngày chỉ gồm một ngày")
        void function04_utcid04_sameDayQueriesWholeHalfOpenDayInterval() {
            LocalDate day = LocalDate.of(2025, 4, 1);
            Instant lastMoment = Instant.parse("2025-04-01T16:59:59.999Z");
            when(transactionRepository.findConfirmedMovementsForReport(any(), any(), any(), any(), any())).thenReturn(List.of(
                movement(InventoryTransactionTypeEnum.IMPORT, 1, lastMoment)));

            statisticsService.handleGetMovements(StatisticsGroupEnum.DAY, day, day);

            ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
            ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);
            verify(transactionRepository).findConfirmedMovementsForReport(from.capture(), to.capture(),
                eq(StockDocumentStatusEnum.COMPLETED), eq(InventoryTransactionTypeEnum.IMPORT), eq(InventoryTransactionTypeEnum.EXPORT));
            assertEquals(day.atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant(), from.getValue());
            assertEquals(day.plusDays(1).atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant(), to.getValue());
        }

        @Test
        @DisplayName("Function04 · UTCID05 – Không có giao dịch")
        void function04_utcid05_noTransactionsReturnsEmptyTotals() {
            when(transactionRepository.findConfirmedMovementsForReport(any(), any(), any(), any(), any())).thenReturn(List.of());

            var result = statisticsService.handleGetMovements(StatisticsGroupEnum.DAY,
                LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 1));

            assertTrue(result.rows().isEmpty());
            assertEquals(0, result.totalImported());
            assertEquals(0, result.totalExported());
        }

        @Test
        @DisplayName("Function04 · UTCID06 – Tham số null hoặc from sau to")
        void function04_utcid06_invalidDateRangeRejectedBeforeRepositoryCall() {
            assertThrows(IllegalArgumentException.class, () -> statisticsService.handleGetMovements(
                StatisticsGroupEnum.DAY, LocalDate.of(2025, 2, 2), LocalDate.of(2025, 2, 1)));
            verifyNoInteractions(transactionRepository);
        }

        @Test
        @DisplayName("Function04 · UTCID07 – IMPORT có change không dương")
        void function04_utcid07_importWithNonPositiveQuantityChangeRejected() {
            when(transactionRepository.findConfirmedMovementsForReport(any(), any(), any(), any(), any())).thenReturn(List.of(
                movement(InventoryTransactionTypeEnum.IMPORT, 0, Instant.parse("2025-01-01T00:00:00Z"))));

            assertThrows(IllegalStateException.class, () -> statisticsService.handleGetMovements(
                StatisticsGroupEnum.DAY, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 1)));
        }

        @Test
        @DisplayName("Function04 · UTCID08 – EXPORT có change không âm")
        void function04_utcid08_exportWithNonNegativeQuantityChangeRejected() {
            when(transactionRepository.findConfirmedMovementsForReport(any(), any(), any(), any(), any())).thenReturn(List.of(
                movement(InventoryTransactionTypeEnum.EXPORT, 1, Instant.parse("2025-01-01T00:00:00Z"))));

            assertThrows(IllegalStateException.class, () -> statisticsService.handleGetMovements(
                StatisticsGroupEnum.DAY, LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 1)));
        }
    }

    @Nested
    @DisplayName("Function40 · Tồn kho cuối kỳ")
    @ExtendWith(MockitoExtension.class)
    class ClosingStockCases {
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
        @DisplayName("Function40 · UTCID01 – Tồn cuối tháng có nhập và xuất")
        void function40_utcid01_calculatesMonthlyClosingBalanceAndExcludesLaterMovements() {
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
        @DisplayName("Function40 · UTCID01 – Tồn cuối tháng có nhập và xuất")
        void function40_utcid01_calculatesClosingBalanceFromNonZeroOpeningStock() {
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
        @DisplayName("Function40 · UTCID02 – Tồn cuối năm")
        void function40_utcid02_calculatesYearlyClosingBalance() {
            Product p = product(1, "SP-01", Instant.parse("2024-01-01T00:00:00Z"));
            InventoryTransaction in2025 = importTx(p, 0, 12, Instant.parse("2025-09-12T03:00:00Z"), 1);
            InventoryTransaction in2026 = importTx(p, 12, 15, Instant.parse("2026-02-12T03:00:00Z"), 2);
            stubValidHistory(p, 15, List.of(in2025, in2026));

            var result = newStatisticsService().handleGetClosingStock(StockPeriodEnum.YEAR, 2025, null);
            assertEquals(LocalDate.of(2025, 12, 31), result.periodEnd());
            assertEquals(12, result.rows().get(0).closingQuantity());
        }

        @Test
        @DisplayName("Function40 · UTCID03 – Sản phẩm tạo sau kỳ chốt")
        void function40_utcid03_excludesProductsCreatedAfterPeriodCutoff() {
            Product p = product(1, "SP-NEW", Instant.parse("2025-09-01T00:00:00Z"));
            stubValidHistory(p, 0, List.of());
            var result = newStatisticsService().handleGetClosingStock(StockPeriodEnum.MONTH, 2025, 8);
            assertTrue(result.rows().isEmpty());
        }

        @Test
        @DisplayName("Function40 · UTCID04 – Kỳ tương lai")
        void function40_utcid04_rejectsFuturePeriodBeforeReadingRepositories() {
            assertThrows(IllegalArgumentException.class,
                () -> newStatisticsService().handleGetClosingStock(StockPeriodEnum.YEAR, 2099, null));
            verifyNoInteractions(inventoryRepository, productRepository, transactionRepository);
        }

        @Test
        @DisplayName("Function40 · UTCID05 – Tháng ngoài 1..12")
        void function40_utcid05_rejectsMonthOutsideRange() {
            assertThrows(IllegalArgumentException.class,
                () -> newStatisticsService().handleGetClosingStock(StockPeriodEnum.MONTH, 2025, 13));
            verifyNoInteractions(inventoryRepository, productRepository, transactionRepository);
        }

        @Test
        @DisplayName("Function40 · UTCID06 – YEAR nhưng truyền month")
        void function40_utcid06_rejectsMonthForYearlyReport() {
            assertThrows(IllegalArgumentException.class,
                () -> newStatisticsService().handleGetClosingStock(StockPeriodEnum.YEAR, 2025, 1));
            verifyNoInteractions(inventoryRepository, productRepository, transactionRepository);
        }

        @Test
        @DisplayName("Function40 · UTCID07 – Số dư tồn hiện tại âm")
        void function40_utcid07_rejectsNegativeCurrentInventory() {
            Product p = product(1, "SP-01", Instant.parse("2024-01-01T00:00:00Z"));
            when(inventoryRepository.findAllWithProductForReport()).thenReturn(List.of(inventory(p, -1)));
            when(productRepository.count()).thenReturn(1L);
            assertThrows(IllegalStateException.class,
                () -> newStatisticsService().handleGetClosingStock(StockPeriodEnum.MONTH, 2025, 7));
        }

        @Test
        @DisplayName("Function40 · UTCID08 – Giao dịch trước/sau không nhất quán")
        void function40_utcid08_rejectsInconsistentTransactionHistory() {
            Product p = product(1, "SP-01", Instant.parse("2024-01-01T00:00:00Z"));
            InventoryTransaction inconsistent = importTx(p, 0, 10, Instant.parse("2025-07-12T03:00:00Z"), 1);
            inconsistent.setQuantityChange(9);
            stubValidHistory(p, 10, List.of(inconsistent));
            assertThrows(IllegalStateException.class,
                () -> newStatisticsService().handleGetClosingStock(StockPeriodEnum.MONTH, 2025, 7));
        }
    }
}
