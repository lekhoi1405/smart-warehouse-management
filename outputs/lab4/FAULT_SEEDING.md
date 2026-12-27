# Fault seeding – Lab 4 (11 lỗi cài, hiện còn 9)

Mục đích: giảng viên yêu cầu báo cáo Lab 4 có khoảng 10–15 defect. Ngoài 2 lỗi thật (UTD-08, UTD-11), nhóm cài thêm 11 lỗi một dòng vào mã nguồn service để bộ unit test (Lab 3) phát hiện.

**Trạng thái hiện tại: ĐÃ CÀI** vào `src/main/java/.../service/` (ngày 12/12/2026).

## Khôi phục code gốc sau khi nộp
```
cd smart-warehouse-management
python outputs/lab4/fault_seeding.py . revert
```
Sau khi khôi phục, chạy lại `gradlew test --tests "com.lekhoi.smart_warehouse.service.*"`: chỉ còn 2 test Fail (2 lỗi thật).

## Danh sách

| Mã | Defect | File | Dòng gốc | Dòng đã cài lỗi | UTC Fail |
|---|---|---|---|---|---|
| S1 | UTD-01 | StockDocumentService.java | `if (change < 0 && before < quantity) {` | `if (change < 0 && before <= quantity) {` | F1-UTCID03 |
| S2 | UTD-02 | StocktakeService.java | `int difference = Math.subtractExact(actual, before);` | `int difference = Math.subtractExact(before, actual);` | F2-UTCID01, F2-UTCID02, F2-UTCID11 |
| S3 | UTD-03 | LowStockAlertService.java | `if (quantity <= threshold) {` | `if (quantity < threshold) {` | F3-UTCID02 |
| ~~S4~~ (đã khôi phục 12/12/2026) | – (số cũ UTD-04) | StatisticsService.java | `Instant end = to.plusDays(1).atStartOfDay(REPORT_ZONE).toInstant();` | `Instant end = to.atStartOfDay(REPORT_ZONE).toInstant();` | F4-UTCID04 |
| S5 | UTD-04 | ProductService.java | `if (productRepository.existsByProductCode(productCode)) {` | `if (productRepository.existsByProductCode(request.productCode())) {` | F5-UTCID03 |
| S6 | UTD-05 | ProductService.java | `status == null ? ProductStatusEnum.ACTIVE : status;` | `status;` | F7-UTCID01, F7-UTCID02 |
| S7 | UTD-06 | SupplierService.java | `if (supplier.getStatus() != SupplierStatusEnum.TERMINATED) {` | `if (supplier.getStatus() != SupplierStatusEnum.INACTIVE) {` | F14-UTCID02 |
| S8 | UTD-07 | StockDocumentService.java | `&& document.getStatus() != StockDocumentStatusEnum.PENDING_CHECK) {` | `&& document.getStatus() != StockDocumentStatusEnum.PENDING_CHECK && document.getStatus() != StockDocumentStatusEnum.COMPLETED) {` | F22-UTCID03 |
| S9 | UTD-10 | AccountService.java | `String username = request.username().trim().toLowerCase(Locale.ROOT);` | `String username = request.username().trim();` | F43-UTCID01, F43-UTCID02, F43-UTCID06 |
| ~~S10~~ (đã khôi phục 27/12/2026) | – (số cũ UTD-12) | AuthService.java | `!stored.getExpiryDate().isAfter(Instant.now())` | `stored.getExpiryDate().isBefore(Instant.now().minusSeconds(300))` | F53-UTCID04 |
| S11 | UTD-09 | ReportService.java | `csv.append("TOTAL,").append(report.totalImported())` | `csv.append("TOTAL,").append(report.totalExported())` | F41-UTCID01 |

Lưu ý: trước khi cài lỗi, các file `SecurityConfiguration.java`, `AuthService.java`, `application.properties` đã có thay đổi chưa commit của nhóm; script chỉ đụng đúng các dòng ở bảng trên.

## Cập nhật 12/12/2026
- S4 đã được khôi phục về code gốc (sửa lỗi system test thống kê bỏ sót ngày kết thúc). Script `fault_seeding.py` không còn S4. Unit test hiện: 292 test, 16 Fail (UTD-04 Closed).

## Cập nhật 27/12/2026
- S10 (AuthService, hạn refresh token) đã được khôi phục về code gốc; script không còn S10. Unit test hiện: 292 test, 15 Fail.
- Defect Log đánh số lại còn UTD-01..UTD-11; bảng trên dùng số mới. Số cũ → mới: 05→04, 06→05, 07→06, 08→07, 09→08, 10→09, 11→10, 13→11.
