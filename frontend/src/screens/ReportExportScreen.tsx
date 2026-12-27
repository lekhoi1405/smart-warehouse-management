import React, { useEffect, useState } from 'react';
import { Download, X } from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { api } from '../services/api';

function createReportPath(
  reportType: 'MOVEMENT' | 'CLOSING',
  format: 'CSV' | 'JSON' | 'PDF',
  groupBy: string,
  fromDate: string,
  toDate: string,
  closingType: string,
  closingYear: number,
  closingMonth: number
) {
  const query = new URLSearchParams({ format });
  if (reportType === 'MOVEMENT') {
    const toIso = (date: string) => { const [day, month, year] = date.split('/'); return `${year}-${month}-${day}`; };
    query.set('groupBy', groupBy);
    query.set('from', toIso(fromDate));
    query.set('to', toIso(toDate));
    return `/reports/movements?${query}`;
  }
  query.set('periodType', closingType);
  query.set('year', String(closingYear));
  if (closingType === 'MONTH') query.set('month', String(closingMonth));
  return `/reports/closing-stock?${query}`;
}

export function ReportExportScreen() {
  const { showToast } = useWms();

  const [reportType, setReportType] = useState<'MOVEMENT' | 'CLOSING'>('MOVEMENT');
  const [format, setFormat] = useState<'CSV' | 'JSON' | 'PDF'>('CSV');
  const [groupBy, setGroupBy] = useState('MONTH');
  const [fromDate, setFromDate] = useState('01/07/2026');
  const [toDate, setToDate] = useState('03/12/2026');
  const [closingType, setClosingType] = useState('MONTH');
  const [closingYear, setClosingYear] = useState(2026);
  const [closingMonth, setClosingMonth] = useState(11);
  const [exportedBanner, setExportedBanner] = useState(false);
  const [previewContent, setPreviewContent] = useState('');
  const [previewPdfUrl, setPreviewPdfUrl] = useState('');

  useEffect(() => {
    let stale = false;
    const path = createReportPath(reportType, format, groupBy, fromDate, toDate, closingType, closingYear, closingMonth);
    let objectUrl = '';
    api.download(path)
      .then(async (blob) => {
        if (stale) return;
        if (format === 'PDF') {
          objectUrl = URL.createObjectURL(new Blob([blob], { type: 'application/pdf' }));
          setPreviewPdfUrl(objectUrl);
          setPreviewContent('');
        } else {
          const content = await blob.text();
          if (!stale) {
            setPreviewPdfUrl('');
            setPreviewContent(content);
          }
        }
      })
      .catch((error) => { if (!stale) showToast(error instanceof Error ? error.message : 'Không tải được dữ liệu xem trước.', 'error'); });
    return () => {
      stale = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [reportType, format, groupBy, fromDate, toDate, closingType, closingYear, closingMonth]);

  const handleDownload = async () => {
    try {
      const path = createReportPath(reportType, format, groupBy, fromDate, toDate, closingType, closingYear, closingMonth);
      const blob = await api.download(path);
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = `smart_warehouse_${reportType.toLowerCase()}_${closingYear}.${format.toLowerCase()}`;
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      URL.revokeObjectURL(url);
      setExportedBanner(true);
    } catch (error) {
      showToast(error instanceof Error ? error.message : 'Không thể tải báo cáo.', 'error');
    }
  };

  return (
    <div className="flex flex-col gap-6 max-w-5xl">
      <div>
        <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
          Xuất báo cáo
        </h1>
        <p className="text-[14px] text-on-surface-muted">
          Chọn loại báo cáo, tham số kỳ và định dạng tệp được hệ thống hỗ trợ (PDF để in ấn/trình bày, CSV hoặc JSON để xử lý dữ liệu).
        </p>
      </div>

      <section className="bg-surface-card border border-border rounded-md p-6 flex flex-col gap-5">
        <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
          <label className="flex flex-col gap-1.5">
            <span className="text-[12px] font-medium text-on-surface">Loại báo cáo</span>
            <select
              value={reportType}
              onChange={(e) => {
                setReportType(e.target.value as 'MOVEMENT' | 'CLOSING');
                setExportedBanner(false);
              }}
              className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
            >
              <option value="MOVEMENT">Thống kê nhập - xuất</option>
              <option value="CLOSING">Tồn kho cuối kỳ</option>
            </select>
          </label>
          <label className="flex flex-col gap-1.5">
            <span className="text-[12px] font-medium text-on-surface">Định dạng xuất</span>
            <select
              value={format}
              onChange={(e) => {
                setFormat(e.target.value as 'CSV' | 'JSON' | 'PDF');
                setExportedBanner(false);
              }}
              className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
            >
              <option value="CSV">CSV (.csv — UTF-8)</option>
              <option value="JSON">JSON (.json)</option>
              <option value="PDF">PDF (.pdf — báo cáo in ấn)</option>
            </select>
          </label>
        </div>

        {reportType === 'MOVEMENT' ? (
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4 pt-2 border-t border-border">
            <label className="flex flex-col gap-1.5">
              <span className="text-[12px] font-medium text-on-surface">Nhóm theo</span>
              <select
                value={groupBy}
                onChange={(e) => setGroupBy(e.target.value)}
                className="px-3 py-2 rounded border border-border text-[14px]"
              >
                <option value="MONTH">MONTH</option>
                <option value="DAY">DAY</option>
                <option value="YEAR">YEAR</option>
              </select>
            </label>
            <label className="flex flex-col gap-1.5">
              <span className="text-[12px] font-medium text-on-surface">Từ ngày</span>
              <input
                type="text"
                value={fromDate}
                onChange={(e) => setFromDate(e.target.value)}
                className="px-3 py-2 rounded border border-border text-[14px] tabular-nums"
              />
            </label>
            <label className="flex flex-col gap-1.5">
              <span className="text-[12px] font-medium text-on-surface">Đến ngày</span>
              <input
                type="text"
                value={toDate}
                onChange={(e) => setToDate(e.target.value)}
                className="px-3 py-2 rounded border border-border text-[14px] tabular-nums"
              />
            </label>
          </div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4 pt-2 border-t border-border">
            <label className="flex flex-col gap-1.5">
              <span className="text-[12px] font-medium text-on-surface">Loại kỳ</span>
              <select
                value={closingType}
                onChange={(e) => setClosingType(e.target.value)}
                className="px-3 py-2 rounded border border-border text-[14px]"
              >
                <option value="MONTH">MONTH</option>
                <option value="YEAR">YEAR</option>
              </select>
            </label>
            <label className="flex flex-col gap-1.5">
              <span className="text-[12px] font-medium text-on-surface">Năm</span>
              <input
                type="number"
                value={closingYear}
                onChange={(e) => setClosingYear(Number(e.target.value))}
                className="px-3 py-2 rounded border border-border text-[14px] tabular-nums"
              />
            </label>
            <label className="flex flex-col gap-1.5">
              <span className="text-[12px] font-medium text-on-surface">Tháng</span>
              <input
                type="number"
                min={1}
                max={12}
                value={closingMonth}
                onChange={(e) => setClosingMonth(Number(e.target.value))}
                className="px-3 py-2 rounded border border-border text-[14px] tabular-nums"
              />
            </label>
          </div>
        )}

        <div className="flex flex-wrap items-center justify-end gap-3 pt-2">
          <button
            type="button"
            onClick={handleDownload}
            className="whitespace-nowrap inline-flex items-center gap-2 px-5 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
          >
            <Download className="w-[18px] h-[18px]" />
            <span>Xuất báo cáo &amp; Tải xuống</span>
          </button>
        </div>
      </section>

      {exportedBanner && (
        <div className="rounded p-3.5 bg-success-container border border-success/30 text-on-success-container flex items-center justify-between gap-3">
          <span className="text-[13px] font-medium">
            Đã tạo và tải xuống tệp báo cáo định dạng {format} thành công.
          </span>
          <button
            type="button"
            onClick={() => setExportedBanner(false)}
            className="text-on-success-container"
          >
            <X className="w-[18px] h-[18px]" />
          </button>
        </div>
      )}

      {/* Preview Box */}
      <section className="bg-surface-card border border-border rounded-md overflow-hidden">
        <div className="px-5 py-3 bg-surface-subtle border-b border-border flex items-center justify-between">
          <span className="text-[12px] font-medium text-on-surface">Xem trước nội dung tệp xuất</span>
          <span className="font-mono text-[11px] font-semibold px-2 py-0.5 rounded bg-primary-container text-on-primary-container">
            {format}
          </span>
        </div>
        {format === 'PDF' ? (
          previewPdfUrl ? (
            <iframe
              title="Xem trước báo cáo PDF"
              src={previewPdfUrl}
              className="w-full h-[640px] bg-surface"
            />
          ) : (
            <div className="p-5 text-[13px] text-on-surface-muted bg-surface">Đang tạo bản xem trước PDF…</div>
          )
        ) : (
          <pre className="p-5 font-mono text-[13px] text-on-surface overflow-x-auto bg-surface max-h-96">
            {previewContent}
          </pre>
        )}
      </section>
    </div>
  );
}
