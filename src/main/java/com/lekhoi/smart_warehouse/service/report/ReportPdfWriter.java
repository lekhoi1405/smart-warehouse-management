package com.lekhoi.smart_warehouse.service.report;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import com.lekhoi.smart_warehouse.domain.dto.StatisticsDTO;
import com.lekhoi.smart_warehouse.util.constant.StatisticsGroupEnum;
import com.lekhoi.smart_warehouse.util.constant.StockPeriodEnum;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPCellEvent;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfTemplate;
import com.lowagie.text.pdf.PdfWriter;

/**
 * Sinh báo cáo PDF (A4) cho thống kê nhập – xuất và tồn kho cuối kỳ.
 * Dùng OpenPDF + font Liberation Sans nhúng sẵn để hiển thị đúng tiếng Việt.
 */
public final class ReportPdfWriter {

    private static final Color PRIMARY = new Color(29, 78, 216);
    private static final Color PRIMARY_DARK = new Color(30, 41, 59);
    private static final Color PRIMARY_LIGHT = new Color(239, 246, 255);
    private static final Color TEXT = new Color(15, 23, 42);
    private static final Color MUTED = new Color(100, 116, 139);
    private static final Color BORDER = new Color(226, 232, 240);
    private static final Color ZEBRA = new Color(248, 250, 252);
    private static final Color IMPORT_COLOR = new Color(37, 99, 235);
    private static final Color EXPORT_COLOR = new Color(14, 165, 233);
    private static final Color POSITIVE = new Color(21, 128, 61);
    private static final Color NEGATIVE = new Color(185, 28, 28);

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter CODE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm");

    private static BaseFont regularBase;
    private static BaseFont boldBase;
    private static BaseFont italicBase;

    private ReportPdfWriter() {
    }

    // ===================== Public API =====================

    public static byte[] movements(StatisticsDTO.MovementResponse report, String preparedBy, ZonedDateTime generatedAt) {
        String code = "BC-NX-" + CODE_TIME.format(generatedAt);
        String period = DATE.format(report.from()) + " – " + DATE.format(report.to());

        return render(code, generatedAt, (doc, writer) -> {
            title(doc, "BÁO CÁO THỐNG KÊ NHẬP – XUẤT KHO",
                "Kỳ báo cáo: " + period + "   •   Nhóm theo: " + groupLabel(report.groupBy()));
            infoBlock(doc, code, generatedAt, preparedBy,
                "Giao dịch từ chứng từ nhập/xuất đã hoàn tất");

            long net = report.totalImported() - report.totalExported();
            kpis(doc, new String[][] {
                { "Tổng số lượng nhập", number(report.totalImported()), "IMPORT" },
                { "Tổng số lượng xuất", number(report.totalExported()), "EXPORT" },
                { "Chênh lệch (nhập − xuất)", signed(net), net >= 0 ? "POS" : "NEG" },
            });

            section(doc, "Chi tiết theo kỳ (" + report.rows().size() + " kỳ)");
            doc.add(movementTable(report));
            if (!report.rows().isEmpty()) legend(doc);
            note(doc, "Ghi chú: Số liệu chỉ tính các giao dịch phát sinh từ chứng từ ở trạng thái Hoàn tất (COMPLETED); "
                + "phiếu nháp, chờ xác nhận hoặc đã hủy không được cộng vào báo cáo. Chênh lệch dương nghĩa là lượng nhập lớn hơn lượng xuất trong kỳ.");
            signatures(doc, preparedBy, generatedAt);
        });
    }

    public static byte[] closingStock(StatisticsDTO.ClosingStockResponse report, String preparedBy, ZonedDateTime generatedAt) {
        String code = "BC-TCK-" + CODE_TIME.format(generatedAt);
        String periodText = report.periodType() == StockPeriodEnum.MONTH
            ? "Tháng " + String.format("%02d", report.month()) + "/" + report.year()
            : "Năm " + report.year();

        return render(code, generatedAt, (doc, writer) -> {
            title(doc, "BÁO CÁO TỒN KHO CUỐI KỲ",
                "Kỳ báo cáo: " + periodText + "   •   Thời điểm chốt số liệu: " + DATE.format(report.periodEnd()));
            infoBlock(doc, code, generatedAt, preparedBy,
                "Tồn đầu kỳ + lịch sử giao dịch đã xác nhận đến ngày chốt");

            long total = report.rows().stream().mapToLong(r -> r.closingQuantity() == null ? 0 : r.closingQuantity()).sum();
            kpis(doc, new String[][] {
                { "Số mặt hàng", number(report.rows().size()), "IMPORT" },
                { "Tổng số lượng tồn cuối kỳ", number(total), "EXPORT" },
                { "Ngày chốt số liệu", DATE.format(report.periodEnd()), "POS" },
            });

            section(doc, "Chi tiết tồn kho theo mặt hàng");
            doc.add(closingTable(report, total));
            note(doc, "Ghi chú: Tồn cuối kỳ = Tồn đầu kỳ + Tổng nhập − Tổng xuất ± Điều chỉnh kiểm kê, tính đến hết ngày "
                + DATE.format(report.periodEnd()) + ". Chỉ liệt kê các mặt hàng đã được tạo trước thời điểm chốt.");
            signatures(doc, preparedBy, generatedAt);
        });
    }

    // ===================== Layout helpers =====================

    @FunctionalInterface
    private interface Body {
        void write(Document doc, PdfWriter writer) throws DocumentException;
    }

    private static byte[] render(String code, ZonedDateTime generatedAt, Body body) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document doc = new Document(PageSize.A4, 40, 40, 78, 56);
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            writer.setPageEvent(new HeaderFooter(code, generatedAt));
            doc.addTitle("Smart Warehouse – " + code);
            doc.addCreator("Smart Warehouse Management");
            doc.open();
            body.write(doc, writer);
            doc.close();
            return out.toByteArray();
        } catch (DocumentException ex) {
            throw new IllegalStateException("PDF report generation failed", ex);
        }
    }

    private static void title(Document doc, String title, String subtitle) throws DocumentException {
        Paragraph t = new Paragraph(title, font(boldBase(), 17, PRIMARY_DARK));
        t.setAlignment(Element.ALIGN_CENTER);
        t.setSpacingBefore(4);
        doc.add(t);

        Paragraph s = new Paragraph(subtitle, font(regularBase(), 10, MUTED));
        s.setAlignment(Element.ALIGN_CENTER);
        s.setSpacingBefore(4);
        s.setSpacingAfter(14);
        doc.add(s);
    }

    private static void infoBlock(Document doc, String code, ZonedDateTime generatedAt, String preparedBy, String source)
            throws DocumentException {
        PdfPTable t = new PdfPTable(new float[] { 1.1f, 2f, 1f, 2.4f });
        t.setWidthPercentage(100);
        t.setSpacingAfter(12);
        addInfo(t, "Mã báo cáo", code);
        addInfo(t, "Ngày lập", DATE_TIME.format(generatedAt));
        addInfo(t, "Người lập", preparedBy);
        addInfo(t, "Nguồn dữ liệu", source);
        doc.add(t);
    }

    private static void addInfo(PdfPTable t, String label, String value) {
        PdfPCell l = new PdfPCell(new Phrase(label, font(regularBase(), 9, MUTED)));
        PdfPCell v = new PdfPCell(new Phrase(value, font(boldBase(), 9.5f, TEXT)));
        for (PdfPCell c : new PdfPCell[] { l, v }) {
            c.setBorder(Rectangle.BOTTOM);
            c.setBorderColor(BORDER);
            c.setPaddingTop(5);
            c.setPaddingBottom(6);
            c.setBackgroundColor(Color.WHITE);
            t.addCell(c);
        }
    }

    private static void kpis(Document doc, String[][] items) throws DocumentException {
        PdfPTable t = new PdfPTable(items.length);
        t.setWidthPercentage(100);
        t.setSpacingAfter(16);
        for (String[] item : items) {
            Color accent = switch (item[2]) {
                case "EXPORT" -> EXPORT_COLOR;
                case "POS" -> POSITIVE;
                case "NEG" -> NEGATIVE;
                default -> IMPORT_COLOR;
            };
            PdfPCell c = new PdfPCell();
            c.setBorder(Rectangle.NO_BORDER);
            c.setPadding(4);
            c.setCellEvent(new CardEvent(accent));
            Paragraph label = new Paragraph(item[0], font(regularBase(), 8.5f, MUTED));
            label.setIndentationLeft(10);
            Paragraph value = new Paragraph(item[1], font(boldBase(), 18, accent));
            value.setIndentationLeft(10);
            value.setSpacingBefore(2);
            c.addElement(label);
            c.addElement(value);
            c.setPaddingTop(10);
            c.setPaddingBottom(12);
            t.addCell(c);
        }
        doc.add(t);
    }

    private static void section(Document doc, String text) throws DocumentException {
        PdfPTable t = new PdfPTable(1);
        t.setWidthPercentage(100);
        t.setSpacingAfter(6);
        PdfPCell c = new PdfPCell(new Phrase(text, font(boldBase(), 11.5f, PRIMARY_DARK)));
        c.setBorder(Rectangle.LEFT);
        c.setBorderColorLeft(PRIMARY);
        c.setBorderWidthLeft(3.5f);
        c.setPaddingLeft(8);
        c.setPaddingTop(1);
        c.setPaddingBottom(4);
        t.addCell(c);
        doc.add(t);
    }

    private static PdfPTable movementTable(StatisticsDTO.MovementResponse report) {
        PdfPTable t = new PdfPTable(new float[] { 0.55f, 1.7f, 1.15f, 1.15f, 1.3f, 2.3f });
        t.setWidthPercentage(100);
        t.setHeaderRows(1);
        header(t, "STT", "Kỳ thống kê", "Tổng nhập", "Tổng xuất", "Chênh lệch", "So sánh nhập / xuất");

        List<StatisticsDTO.MovementRow> rows = report.rows();
        if (rows.isEmpty()) {
            emptyRow(t, 6, "Không có giao dịch nào trong kỳ đã chọn");
            return t;
        }
        long max = rows.stream().mapToLong(r -> Math.max(r.imported(), r.exported())).max().orElse(1);
        int i = 0;
        for (StatisticsDTO.MovementRow r : rows) {
            Color bg = i % 2 == 0 ? Color.WHITE : ZEBRA;
            long net = r.imported() - r.exported();
            body(t, String.valueOf(++i), bg, Element.ALIGN_CENTER, TEXT, false);
            body(t, periodLabel(report.groupBy(), r.period()), bg, Element.ALIGN_LEFT, TEXT, false);
            body(t, number(r.imported()), bg, Element.ALIGN_RIGHT, TEXT, false);
            body(t, number(r.exported()), bg, Element.ALIGN_RIGHT, TEXT, false);
            body(t, signed(net), bg, Element.ALIGN_RIGHT, net >= 0 ? POSITIVE : NEGATIVE, false);
            PdfPCell bar = baseCell(bg);
            bar.setFixedHeight(20);
            bar.setCellEvent(new BarEvent(new double[] { ratio(r.imported(), max), ratio(r.exported(), max) },
                new Color[] { IMPORT_COLOR, EXPORT_COLOR }));
            t.addCell(bar);
        }
        long totalNet = report.totalImported() - report.totalExported();
        total(t, "", "TỔNG CỘNG", number(report.totalImported()), number(report.totalExported()), signed(totalNet), "");
        return t;
    }

    private static PdfPTable closingTable(StatisticsDTO.ClosingStockResponse report, long total) {
        PdfPTable t = new PdfPTable(new float[] { 0.55f, 1.15f, 3f, 0.8f, 1.2f, 2f });
        t.setWidthPercentage(100);
        t.setHeaderRows(1);
        header(t, "STT", "Mã SP", "Tên sản phẩm", "ĐVT", "Tồn cuối kỳ", "Tỷ trọng");

        List<StatisticsDTO.ClosingStockRow> rows = report.rows();
        if (rows.isEmpty()) {
            emptyRow(t, 6, "Không có dữ liệu tồn kho cho kỳ đã chọn");
            return t;
        }
        int i = 0;
        for (StatisticsDTO.ClosingStockRow r : rows) {
            Color bg = i % 2 == 0 ? Color.WHITE : ZEBRA;
            long qty = r.closingQuantity() == null ? 0 : r.closingQuantity();
            double share = total == 0 ? 0 : (double) qty / total;
            body(t, String.valueOf(++i), bg, Element.ALIGN_CENTER, TEXT, false);
            body(t, r.productCode(), bg, Element.ALIGN_LEFT, TEXT, true);
            body(t, r.productName(), bg, Element.ALIGN_LEFT, TEXT, false);
            body(t, r.unit(), bg, Element.ALIGN_CENTER, TEXT, false);
            body(t, number(qty), bg, Element.ALIGN_RIGHT, TEXT, true);
            PdfPCell bar = baseCell(bg);
            bar.setFixedHeight(20);
            bar.setCellEvent(new ShareEvent(share));
            t.addCell(bar);
        }
        total(t, "", "", "TỔNG CỘNG", "", number(total), "100%");
        return t;
    }

    private static void header(PdfPTable t, String... titles) {
        for (String title : titles) {
            PdfPCell c = new PdfPCell(new Phrase(title, font(boldBase(), 9, Color.WHITE)));
            c.setBackgroundColor(PRIMARY);
            c.setBorderColor(PRIMARY);
            c.setHorizontalAlignment(Element.ALIGN_CENTER);
            c.setVerticalAlignment(Element.ALIGN_MIDDLE);
            c.setPaddingTop(6);
            c.setPaddingBottom(7);
            t.addCell(c);
        }
    }

    private static PdfPCell baseCell(Color bg) {
        PdfPCell c = new PdfPCell();
        c.setBackgroundColor(bg);
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColor(BORDER);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setPaddingTop(5);
        c.setPaddingBottom(6);
        c.setPaddingLeft(6);
        c.setPaddingRight(6);
        return c;
    }

    private static void body(PdfPTable t, String text, Color bg, int align, Color color, boolean bold) {
        PdfPCell c = baseCell(bg);
        c.setPhrase(new Phrase(text == null ? "" : text, font(bold ? boldBase() : regularBase(), 9, color)));
        c.setHorizontalAlignment(align);
        t.addCell(c);
    }

    private static void total(PdfPTable t, String... values) {
        int[] aligns = { Element.ALIGN_CENTER, Element.ALIGN_LEFT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT };
        for (int i = 0; i < values.length; i++) {
            PdfPCell c = new PdfPCell(new Phrase(values[i], font(boldBase(), 9.5f, PRIMARY_DARK)));
            c.setBackgroundColor(PRIMARY_LIGHT);
            c.setBorder(Rectangle.TOP | Rectangle.BOTTOM);
            c.setBorderColor(PRIMARY);
            c.setBorderWidthTop(1.2f);
            c.setHorizontalAlignment(aligns[Math.min(i, aligns.length - 1)]);
            c.setVerticalAlignment(Element.ALIGN_MIDDLE);
            c.setPaddingTop(6);
            c.setPaddingBottom(7);
            c.setPaddingLeft(6);
            c.setPaddingRight(6);
            t.addCell(c);
        }
    }

    private static void emptyRow(PdfPTable t, int span, String text) {
        PdfPCell c = baseCell(Color.WHITE);
        c.setColspan(span);
        c.setPhrase(new Phrase(text, font(italicBase(), 9.5f, MUTED)));
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        c.setPaddingTop(14);
        c.setPaddingBottom(14);
        t.addCell(c);
    }

    private static void legend(Document doc) throws DocumentException {
        Paragraph p = new Paragraph();
        p.setSpacingBefore(6);
        p.add(new Chunk("■ ", font(boldBase(), 9, IMPORT_COLOR)));
        p.add(new Chunk("Tổng nhập     ", font(regularBase(), 8.5f, MUTED)));
        p.add(new Chunk("■ ", font(boldBase(), 9, EXPORT_COLOR)));
        p.add(new Chunk("Tổng xuất  (độ dài thanh tỷ lệ với kỳ có số lượng lớn nhất)", font(regularBase(), 8.5f, MUTED)));
        doc.add(p);
    }

    private static void note(Document doc, String text) throws DocumentException {
        Paragraph p = new Paragraph(text, font(italicBase(), 8.5f, MUTED));
        p.setSpacingBefore(10);
        p.setLeading(12);
        doc.add(p);
    }

    private static void signatures(Document doc, String preparedBy, ZonedDateTime generatedAt) throws DocumentException {
        Paragraph place = new Paragraph(String.format("TP. Hồ Chí Minh, ngày %02d tháng %02d năm %d",
            generatedAt.getDayOfMonth(), generatedAt.getMonthValue(), generatedAt.getYear()), font(italicBase(), 9.5f, TEXT));
        place.setAlignment(Element.ALIGN_RIGHT);
        place.setSpacingBefore(18);
        place.setSpacingAfter(6);
        doc.add(place);

        PdfPTable t = new PdfPTable(2);
        t.setWidthPercentage(100);
        t.setKeepTogether(true);
        signCell(t, "NGƯỜI LẬP BIỂU", preparedBy);
        signCell(t, "QUẢN LÝ KHO", "");
        doc.add(t);
    }

    private static void signCell(PdfPTable t, String role, String name) {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        Paragraph r = new Paragraph(role, font(boldBase(), 10, TEXT));
        r.setAlignment(Element.ALIGN_CENTER);
        Paragraph hint = new Paragraph("(Ký, ghi rõ họ tên)", font(italicBase(), 8.5f, MUTED));
        hint.setAlignment(Element.ALIGN_CENTER);
        Paragraph n = new Paragraph(name, font(boldBase(), 10, TEXT));
        n.setAlignment(Element.ALIGN_CENTER);
        n.setSpacingBefore(48);
        c.addElement(r);
        c.addElement(hint);
        c.addElement(n);
        t.addCell(c);
    }

    // ===================== Formatting =====================

    private static String number(long value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator('.');
        return new DecimalFormat("#,##0", symbols).format(value);
    }

    private static String signed(long value) {
        return (value > 0 ? "+" : value < 0 ? "−" : "") + number(Math.abs(value));
    }

    private static double ratio(long value, long max) {
        return max <= 0 ? 0 : Math.min(1.0, (double) value / max);
    }

    private static String groupLabel(StatisticsGroupEnum group) {
        if (group == null) return "";
        return switch (group) {
            case DAY -> "Ngày";
            case MONTH -> "Tháng";
            case YEAR -> "Năm";
        };
    }

    private static String periodLabel(StatisticsGroupEnum group, String period) {
        if (period == null) return "";
        try {
            if (group == StatisticsGroupEnum.DAY) return DATE.format(LocalDate.parse(period));
            if (group == StatisticsGroupEnum.MONTH && period.length() == 7) {
                return "Tháng " + period.substring(5, 7) + "/" + period.substring(0, 4);
            }
            if (group == StatisticsGroupEnum.YEAR) return "Năm " + period;
        } catch (RuntimeException ignored) {
            // Giữ nguyên chuỗi kỳ nếu không đúng định dạng mong đợi.
        }
        return period;
    }

    // ===================== Fonts =====================

    private static Font font(BaseFont base, float size, Color color) {
        return new Font(base, size, Font.NORMAL, color);
    }

    private static synchronized BaseFont regularBase() {
        if (regularBase == null) regularBase = loadFont("LiberationSans-Regular.ttf");
        return regularBase;
    }

    private static synchronized BaseFont boldBase() {
        if (boldBase == null) boldBase = loadFont("LiberationSans-Bold.ttf");
        return boldBase;
    }

    private static synchronized BaseFont italicBase() {
        if (italicBase == null) italicBase = loadFont("LiberationSans-Italic.ttf");
        return italicBase;
    }

    private static BaseFont loadFont(String file) {
        try (InputStream in = ReportPdfWriter.class.getResourceAsStream("/fonts/" + file)) {
            if (in == null) throw new IllegalStateException("Missing font resource: " + file);
            byte[] bytes = in.readAllBytes();
            return BaseFont.createFont(file, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, true, bytes, null);
        } catch (IOException | DocumentException ex) {
            throw new IllegalStateException("Cannot load font " + file, ex);
        }
    }

    // ===================== Page & cell events =====================

    private static final class HeaderFooter extends PdfPageEventHelper {
        private final String code;
        private final ZonedDateTime generatedAt;
        private PdfTemplate totalPages;

        HeaderFooter(String code, ZonedDateTime generatedAt) {
            this.code = code;
            this.generatedAt = generatedAt;
        }

        @Override
        public void onOpenDocument(PdfWriter writer, Document document) {
            totalPages = writer.getDirectContent().createTemplate(30, 12);
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte cb = writer.getDirectContent();
            Rectangle page = document.getPageSize();
            float left = document.left();
            float right = document.right();

            // Header band
            float top = page.getTop() - 26;
            cb.saveState();
            cb.setColorFill(PRIMARY);
            cb.roundRectangle(left, top - 20, 20, 20, 4);
            cb.fill();
            cb.restoreState();
            ColumnText.showTextAligned(cb, Element.ALIGN_CENTER,
                new Phrase("SW", font(boldBase(), 8.5f, Color.WHITE)), left + 10, top - 13, 0);
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                new Phrase("SMART WAREHOUSE", font(boldBase(), 11, PRIMARY_DARK)), left + 27, top - 8, 0);
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                new Phrase("Hệ thống quản lý kho hàng thông minh", font(regularBase(), 8, MUTED)), left + 27, top - 19, 0);
            ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT,
                new Phrase(code, font(boldBase(), 8.5f, PRIMARY_DARK)), right, top - 8, 0);
            ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT,
                new Phrase("Xuất lúc " + DATE_TIME.format(generatedAt), font(regularBase(), 8, MUTED)), right, top - 19, 0);
            cb.saveState();
            cb.setColorStroke(PRIMARY);
            cb.setLineWidth(1.4f);
            cb.moveTo(left, top - 27);
            cb.lineTo(right, top - 27);
            cb.stroke();
            cb.restoreState();

            // Footer
            float bottom = document.bottom() - 22;
            cb.saveState();
            cb.setColorStroke(BORDER);
            cb.setLineWidth(0.6f);
            cb.moveTo(left, bottom + 12);
            cb.lineTo(right, bottom + 12);
            cb.stroke();
            cb.restoreState();
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT,
                new Phrase("Báo cáo được tạo tự động bởi Smart Warehouse Management", font(regularBase(), 7.5f, MUTED)), left, bottom, 0);
            String pageText = "Trang " + writer.getPageNumber() + " / ";
            float textWidth = regularBase().getWidthPoint(pageText, 7.5f);
            float x = right - textWidth - 14;
            ColumnText.showTextAligned(cb, Element.ALIGN_LEFT, new Phrase(pageText, font(regularBase(), 7.5f, MUTED)), x, bottom, 0);
            cb.addTemplate(totalPages, x + textWidth, bottom);
        }

        @Override
        public void onCloseDocument(PdfWriter writer, Document document) {
            ColumnText.showTextAligned(totalPages, Element.ALIGN_LEFT,
                new Phrase(String.valueOf(writer.getPageNumber() - 1), font(regularBase(), 7.5f, MUTED)), 0, 0, 0);
        }
    }

    private static final class CardEvent implements PdfPCellEvent {
        private final Color accent;

        CardEvent(Color accent) {
            this.accent = accent;
        }

        @Override
        public void cellLayout(PdfPCell cell, Rectangle rect, PdfContentByte[] canvases) {
            PdfContentByte cb = canvases[PdfPTable.BACKGROUNDCANVAS];
            float x = rect.getLeft() + 3;
            float y = rect.getBottom() + 3;
            float w = rect.getWidth() - 6;
            float h = rect.getHeight() - 6;
            cb.saveState();
            cb.setColorFill(ZEBRA);
            cb.setColorStroke(BORDER);
            cb.setLineWidth(0.7f);
            cb.roundRectangle(x, y, w, h, 5);
            cb.fillStroke();
            cb.setColorFill(accent);
            cb.roundRectangle(x, y, 4, h, 2);
            cb.fill();
            cb.restoreState();
        }
    }

    private static final class BarEvent implements PdfPCellEvent {
        private final double[] ratios;
        private final Color[] colors;

        BarEvent(double[] ratios, Color[] colors) {
            this.ratios = ratios;
            this.colors = colors;
        }

        @Override
        public void cellLayout(PdfPCell cell, Rectangle rect, PdfContentByte[] canvases) {
            PdfContentByte cb = canvases[PdfPTable.LINECANVAS];
            float maxWidth = rect.getWidth() - 14;
            float barHeight = 4.2f;
            float y = rect.getBottom() + rect.getHeight() / 2 + 1;
            cb.saveState();
            for (int i = 0; i < ratios.length; i++) {
                float w = (float) Math.max(ratios[i] > 0 ? 1.5 : 0, ratios[i] * maxWidth);
                cb.setColorFill(colors[i]);
                cb.roundRectangle(rect.getLeft() + 7, y - i * (barHeight + 2.2f), w, barHeight, 1.5f);
                cb.fill();
            }
            cb.restoreState();
        }
    }

    private static final class ShareEvent implements PdfPCellEvent {
        private final double share;

        ShareEvent(double share) {
            this.share = share;
        }

        @Override
        public void cellLayout(PdfPCell cell, Rectangle rect, PdfContentByte[] canvases) {
            PdfContentByte cb = canvases[PdfPTable.LINECANVAS];
            float labelWidth = 34;
            float maxWidth = rect.getWidth() - labelWidth - 14;
            float y = rect.getBottom() + rect.getHeight() / 2 - 2.5f;
            float x = rect.getLeft() + 7;
            cb.saveState();
            cb.setColorFill(BORDER);
            cb.roundRectangle(x, y, maxWidth, 5, 2);
            cb.fill();
            cb.setColorFill(IMPORT_COLOR);
            cb.roundRectangle(x, y, (float) Math.max(share > 0 ? 1.5 : 0, share * maxWidth), 5, 2);
            cb.fill();
            cb.restoreState();
            ColumnText.showTextAligned(cb, Element.ALIGN_RIGHT,
                new Phrase(String.format(Locale.ROOT, "%.1f%%", share * 100).replace('.', ','), font(regularBase(), 8, TEXT)),
                rect.getRight() - 6, y - 0.5f, 0);
        }
    }
}
