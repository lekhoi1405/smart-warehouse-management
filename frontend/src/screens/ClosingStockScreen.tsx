import React, { useEffect, useMemo, useState } from 'react';
import { AlertTriangle, Download } from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { formatVnNumber } from '../data/seedData';
import { api } from '../services/api';

export function ClosingStockScreen() {
  const { navigate, showToast, can } = useWms();

  const [periodType, setPeriodType] = useState<'MONTH' | 'YEAR'>('MONTH');
  const [year, setYear] = useState('2026');
  const [month, setMonth] = useState('11');
  const [queried, setQueried] = useState({ periodType: 'MONTH', year: '2026', month: '11' });
  const [closingRows, setClosingRows] = useState<Array<{ id: string; code: string; name: string; unit: string; closingQty: number }>>([]);
  const [serverPeriodEnd, setServerPeriodEnd] = useState('');

  useEffect(() => {
    const query = new URLSearchParams({ periodType: queried.periodType, year: queried.year });
    if (queried.periodType === 'MONTH') query.set('month', queried.month);
    api.get<{ periodEnd?: string; rows?: Array<{ productId: number; productCode: string; productName: string; unit: string; closingQuantity: number }> }>(`/statistics/closing-stock?${query}`)
      .then((response) => {
        setClosingRows((response.rows ?? []).map((row) => ({ id: String(row.productId), code: row.productCode, name: row.productName, unit: row.unit, closingQty: row.closingQuantity })));
        setServerPeriodEnd(response.periodEnd ?? '');
      })
      .catch((error) => showToast(error instanceof Error ? error.message : 'Không tải được tồn kho cuối kỳ.', 'error'));
  }, [queried]);

  const isUnfinished =
    (queried.periodType === 'MONTH' && queried.year === '2026' && queried.month === '12') ||
    (queried.periodType === 'YEAR' && queried.year === '2026');

  const periodEndLabel = useMemo(() => {
    if (serverPeriodEnd) return new Date(`${serverPeriodEnd}T00:00:00`).toLocaleDateString('en-GB');
    if (queried.periodType === 'YEAR') return `31/12/${queried.year}`;
    if (queried.month === '11') return `30/11/${queried.year}`;
    if (queried.month === '10') return `31/10/${queried.year}`;
    return `31/12/${queried.year}`;
  }, [queried, serverPeriodEnd]);

  return (
    <>
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
            Tồn kho cuối kỳ
          </h1>
          <p className="text-[14px] text-on-surface-muted">
            Tái dựng tồn kho cuối kỳ dựa trên số dư đầu kỳ và lịch sử giao dịch đã xác nhận.
          </p>
        </div>
        {can('REPORT_EXPORT') && <button
          type="button"
          onClick={() => navigate('report-export')}
          className="whitespace-nowrap inline-flex items-center gap-2 px-4 py-2.5 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px] shrink-0"
        >
          <Download className="w-[18px] h-[18px]" />
          <span>Xuất báo cáo cuối kỳ</span>
        </button>}
      </div>

      {/* Filters */}
      <section className="bg-surface-card border border-border rounded-md p-4 grid grid-cols-1 md:grid-cols-12 gap-4 items-end">
        <label className="md:col-span-3 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Loại kỳ</span>
          <select
            value={periodType}
            onChange={(e) => setPeriodType(e.target.value as 'MONTH' | 'YEAR')}
            className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
          >
            <option value="MONTH">Theo tháng (MONTH)</option>
            <option value="YEAR">Theo năm (YEAR)</option>
          </select>
        </label>

        <label className="md:col-span-3 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Năm</span>
          <select
            value={year}
            onChange={(e) => setYear(e.target.value)}
            className="px-3 py-2 rounded border border-border text-[14px] tabular-nums focus:outline-none focus:border-primary"
          >
            <option value="2026">2026</option>
            <option value="2025">2025</option>
            <option value="2024">2024</option>
          </select>
        </label>

        {periodType === 'MONTH' && (
          <label className="md:col-span-3 flex flex-col gap-1.5">
            <span className="text-[12px] font-medium text-on-surface">Tháng</span>
            <select
              value={month}
              onChange={(e) => setMonth(e.target.value)}
              className="px-3 py-2 rounded border border-border text-[14px] tabular-nums focus:outline-none focus:border-primary"
            >
              <option value="11">Tháng 11 (Đã kết thúc)</option>
              <option value="10">Tháng 10 (Đã kết thúc)</option>
              <option value="12">Tháng 12 (Chưa kết thúc)</option>
            </select>
          </label>
        )}

        <div className={periodType === 'MONTH' ? 'md:col-span-3' : 'md:col-span-6'}>
          <button
            type="button"
            onClick={() => setQueried({ periodType, year, month })}
            className="w-full px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
          >
            Tra cứu tồn cuối kỳ
          </button>
        </div>
      </section>

      {/* Warning for unfinished period */}
      {isUnfinished && (
        <div
          role="alert"
          className="rounded p-3.5 bg-warning-container border border-warning/40 text-on-warning-container flex items-center gap-2.5"
        >
          <AlertTriangle className="w-5 h-5 shrink-0" />
          <span className="text-[13px] font-medium">
            Kỳ {queried.periodType === 'MONTH' ? `Tháng ${queried.month}/${queried.year}` : `Năm ${queried.year}`}{' '}
            chưa kết thúc (ngày hiện tại: 03/12/2026). Không thể chốt số liệu tồn kho cuối kỳ cho kỳ
            chưa hoàn tất.
          </span>
        </div>
      )}

      {/* Summary Info */}
      <section className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="bg-surface-card border border-border rounded-md p-4">
          <span className="text-[12px] font-medium text-on-surface-muted">Kỳ thống kê đã chọn</span>
          <p className="font-semibold text-[18px] text-on-surface mt-1">
            {queried.periodType === 'MONTH'
              ? `Tháng ${queried.month} / ${queried.year}`
              : `Năm ${queried.year}`}
          </p>
        </div>
        <div className="bg-surface-card border border-border rounded-md p-4">
          <span className="text-[12px] font-medium text-on-surface-muted">Ngày kết thúc kỳ</span>
          <p className="font-semibold text-[18px] text-on-surface tabular-nums mt-1">
            {periodEndLabel}
          </p>
        </div>
        <div className="bg-surface-card border border-border rounded-md p-4">
          <span className="text-[12px] font-medium text-on-surface-muted">Số lượng sản phẩm</span>
          <p className="font-semibold text-[18px] text-primary tabular-nums mt-1">
            {closingRows.length} sản phẩm
          </p>
        </div>
      </section>

      {/* Closing Stock Table */}
      <section className="bg-surface-card border border-border rounded-md overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead className="bg-surface-subtle border-b border-border">
              <tr>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Mã sản phẩm
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Tên sản phẩm
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Đơn vị tính
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Số lượng tồn cuối kỳ
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {closingRows.map((r) => (
                <tr key={r.id} className="hover:bg-surface">
                  <td className="px-4 py-3.5 font-mono text-[13px]">{r.code}</td>
                  <td className="px-4 py-3.5 text-[14px] font-medium">{r.name}</td>
                  <td className="px-4 py-3.5 text-[14px]">{r.unit}</td>
                  <td className="px-4 py-3.5 text-right font-semibold tabular-nums">
                    {formatVnNumber(r.closingQty)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </>
  );
}
