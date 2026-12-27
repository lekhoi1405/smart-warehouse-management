# Lab 4 – Tiến độ & hướng dẫn tiếp tục (cập nhật 12/12/2026)

Đề Lab 4 (SE113): chạy automation test của Lab 3 → ghi kết quả vào "Unit Test Case" (Lab2_Final.xlsx) → log lỗi vào **Unit Test Defect Log.xls**;
chạy 25 TC hộp đen của Lab 1 → ghi kết quả vào "System Test Case" (SE113_MidTerm_Lab1_UnitTest.xlsx) → log lỗi vào **System Test Defect Log.xls**.
Người thực thi (Executed By / Created by): **Đặng Nguyễn Huy Hoàng**.

## Đã làm
1. Đối chiếu 282 UTC trong sheet "Case Details" của Lab2_Final.xlsx (Function1–58) với test JUnit → `UTC_JUnit_Mapping.csv` (mỗi UTC ↔ ≥1 test, mỗi test service ↔ ≥1 UTC, đã kiểm tra khớp 100% tên method).
2. Viết thêm 56 test JUnit 5 cho các UTC chưa có test (Lab 3):
   - `service/ProductServiceAdditionalTest.java` (F5–F9)
   - `service/SupplierServiceAdditionalTest.java` (F10, F12, F13; F10-UTCID05/06 kiểm tra Bean Validation trên DTO)
   - `service/InventoryServiceAdditionalTest.java` (F15, F17)
   - `service/stockDocumentService/StockDocumentServiceTest3.java` (F19, F23–F25)
   - `service/stocktakeService/StocktakeServiceTest3.java` (F26–F30)
   - thêm `function37_rejectsNewAlertUntilItHasBeenRead` vào `RemainingStocktakeAndAlertTests.java`
   Tên test mới theo quy ước `functionNN_utcidXX_moTa`.
3. Tổng: 292 test service + 1 `contextLoads` (cần MySQL).

## Ghi chú cho Lab2_Final.xlsx
- Function37-UTCID01: Expected cũ "NEW → PROCESSING" trái với State Machine SRS (Bảng 3.10: Mới → Đã xem → Đang xử lý). Code từ chối NEW là đúng SRS → cần sửa Expected của UTC này thành "Từ chối, yêu cầu xem cảnh báo trước".
- 2 lỗi thật đã phát hiện trước đó (defect log 11/12):
  - Function55-UTCID02: `AuthService.handleGetCurrentAccount` ném NullPointerException khi không có Authentication.
  - Function40-UTCID01: `StatisticsService.handleGetClosingStock` không tính được tồn cuối kỳ khi tồn đầu kỳ ≠ 0.
- Template defect log chỉ cho phép: Type = User Interface / Business Logic / Feature missing / Coding Logic; Severity = Fatal / Serious / Medium / Cosmetic; Priority = Immediately / High / Medium / Low; Status = Open / Pending / Closed.
  (Bản defect log 11/12 dùng "Functional/Major" → không đúng danh sách của template.)

## Cập nhật 12/12/2026 (11:45) – phần Unit đã xong
- Chạy được Gradle trong môi trường Claude (JDK 21; bản copy bỏ plugin foojay). Baseline: 292 test, 2 Fail (2 lỗi thật).
- Đã cài 11 lỗi (S1–S11, xem FAULT_SEEDING.md) vào source thật → 292 test, 17 Fail → 18 UTC Failed → 13 defect UTD-01..UTD-13.
- `Lab2_Final_Lab4.xlsx`: điền P/F, Executed Date, Defect ID cho 58 sheet; Test Report; All Service Report; Case Details (+ cột JUnit test); Cover v1.1; sửa sheet Function4; sửa Expected F37-UTCID01.
- `Unit Test Defect Log.xls`: 13 defect theo template (+ sheet "Ghi chú" phân biệt lỗi thật/lỗi cài).
- `junit/`: báo cáo HTML, XML kết quả, log Gradle.
- Còn treo: All Service Report có dòng Function59 (JwtTokenService.createAccessToken, 4 UTC) nhưng không có sheet / Case Details / test → đang để Untested.

## Việc còn lại
- [x] Chạy `gradlew test --tests "com.lekhoi.smart_warehouse.service.*"` (Java 21+). Cần mạng tới repo.maven.apache.org, services.gradle.org, plugins.gradle.org hoặc chạy trên máy Windows.
- [x] Đọc `build/test-results/test/*.xml`, điền P/F + Executed Date + Defect ID vào từng sheet FunctionN, Test Report, All Service Report, Case Details của Lab2_Final.xlsx.
- [x] Tạo `Unit Test Defect Log.xls` từ template.
- [x] Bật MySQL + backend (8081) + frontend (3000), chạy 25 TC Lab 1 qua trình duyệt, ghi kết quả + ảnh minh chứng.
- [x] Tạo `System Test Defect Log.xls` từ template.

## Yêu cầu bổ sung của giảng viên: cần 10–15 defect cho Lab 4
Hiện có 2 lỗi thật (F40-UTCID01, F55-UTCID02). Chèn thêm **11 lỗi có chủ đích (fault seeding)** vào mã nguồn production
→ tổng 13 test Fail. Mỗi lỗi chỉ sửa 1 dòng; GHI LẠI dòng gốc/dòng lỗi vào `outputs/lab4/FAULT_SEEDING.md` để khôi phục sau khi nộp.
Không chạm vào test. Sau khi chèn: chạy test, xác nhận đúng các test dưới đây Fail và không test nào khác Fail.

| # | File (service) | Thay đổi (gốc → lỗi) | UTC mong đợi Fail | Type / Severity / Priority |
|---|---|---|---|---|
| S1 | StockDocumentService.handleConfirmDocument | `before < quantity` → `before <= quantity` | F1-UTCID03 (xuất đúng bằng tồn) | Coding Logic / Serious / High |
| S2 | StocktakeService.handleConfirmStocktake | `Math.subtractExact(actual, before)` → `(before, actual)` | F2-UTCID01, 02, 11 | Coding Logic / Fatal / Immediately |
| S3 | LowStockAlertService.synchronizeForProduct (dòng ~48) | `quantity <= threshold` → `quantity < threshold` | F3-UTCID02 (tồn = ngưỡng) | Business Logic / Serious / High |
| S4 | StatisticsService.handleGetMovements (dòng 53) | `to.plusDays(1).atStartOfDay` → `to.atStartOfDay` | F4-UTCID04 (khoảng 1 ngày) | Coding Logic / Medium / Medium |
| S5 | ProductService.handleCreateProduct | kiểm tra trùng dùng `request.productCode()` thay vì `productCode` đã trim | F5-UTCID03 | Coding Logic / Medium / Medium |
| S6 | ProductService.handleGetAllProducts | `status == null ? ACTIVE : status` → `status` | F7-UTCID02 (+ có thể F7-UTCID01) | Business Logic / Medium / Medium |
| S7 | SupplierService.handleDeleteSupplier | bỏ điều kiện `!= TERMINATED` (luôn set INACTIVE) | F14-UTCID02 | Business Logic / Medium / Low |
| S8 | StockDocumentService.handleCancelDocument | cho phép hủy cả COMPLETED (bỏ kiểm tra COMPLETED) | F22-UTCID03 | Business Logic / Serious / High |
| S9 | AccountService.handleCreateAccount (dòng 53) | bỏ `.toLowerCase(Locale.ROOT)` | F43-UTCID02/06 (+ có thể 01, 03) | Coding Logic / Medium / Medium |
| S10 | AuthService.handleRefresh (dòng 70) | `!stored.getExpiryDate().isAfter(now)` → `stored.getExpiryDate().isBefore(now.minus 1 ngày)` hoặc bỏ kiểm tra hết hạn | F53-UTCID04 (token hết hạn) | Coding Logic / Serious / Immediately |
| S11 | ReportService (dòng 72) | bỏ BOM `"﻿"` khi xuất CSV | F41-UTCID01, F42-UTCID01 | User Interface / Cosmetic / Low |

Sau khi chạy: dùng test Fail thực tế (đọc từ XML) để điền Lab2 và Unit Test Defect Log; điều chỉnh bảng nếu số test Fail khác dự kiến.
Đề xuất: ghi chú trong báo cáo rằng S1–S11 là lỗi cài có chủ đích (fault seeding) theo yêu cầu bài lab.

## Cập nhật 12/12/2026 (12:10) – phần System đã xong
- Chạy 25 TC Lab 1 trên localhost:3000 bằng trình duyệt tích hợp: 14 Pass / 9 Fail / 2 N/A (Blocked: TS-FR13-01, TS-FR13-02 vì chưa có kỳ đã kết thúc có dữ liệu).
- `SE113_Lab1_SystemTest_Lab4.xlsx`: Result, Test date, Note (actual + Defect ID); Cover v1.1; Test Report tự tính (coverage 100%, successful 60.9%).
- `System Test Defect Log.xls`: 12 defect ST-01..ST-12 (+ sheet Ghi chú). ST-06 là biểu hiện của lỗi cài S4.
- Dữ liệu/tài khoản test đã tạo: kho_02, ql_lab4, SP001, NCC01, PN-2026-0003, PX-2026-0002, PN-2026-0004 (DRAFT).

## Cập nhật 12/12/2026 (13:00) – sửa ST-06, ST-12 + dữ liệu kỳ cũ
- ST-06: khôi phục S4 trong StatisticsService (backend đã restart). Unit retest: 292 test, 16 Fail → UTD-04 Closed.
- ST-12: sửa frontend SourceCode/src/context/WmsContext.tsx (mapAccount tách quyền kế thừa / cấp trực tiếp; can/has dùng hasPermission). Bản gốc: outputs/lab4/backup_frontend/WmsContext.tsx.orig.
- Nạp lab4_seed_ky_cu.sql (5 SP, 3 NCC, 114 phiếu 01/2025–11/2026). Đồng bộ cảnh báo: SP-103, SP-104, SP001 dưới ngưỡng.
- System retest: 17 Pass / 8 Fail / 0 N/A; System Defect Log còn 10 defect ST-01..ST-10 (đã đánh số lại).

## Cập nhật 12/12/2026 (13:40) – sắp xếp lại test/service
- 11 file test, mỗi service 1 file: Account, Auth, Authority, Inventory, LowStockAlert, Product, Report, Statistics, StockDocument, Stocktake, Supplier (+ SmartWarehouseApplicationTests).
- Service có nhiều bộ test → nhóm bằng @Nested (giữ nguyên fixture gốc). Tên method: functionXX_utcidYY[_ZZ]_moTa; test ngoài UTC: functionXX_extra_moTa (5 test phân trang). Mọi test có @DisplayName lấy từ Case Details.
- Chạy lại: 292 test, 16 Failed – đúng các UTC như trước. Bản test cũ: outputs/lab4/backup_tests_old/.
- Đã cập nhật: UTC_JUnit_Mapping.csv, Lab2 (cột JUnit test, Cover v1.3), Unit Test Defect Log (tên test).
