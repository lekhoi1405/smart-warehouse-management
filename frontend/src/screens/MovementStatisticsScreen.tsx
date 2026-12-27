import React, { useEffect, useMemo, useState } from 'react';
import { ArrowDownLeft, ArrowUpRight, Download } from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { formatVnNumber } from '../data/seedData';
import { api } from '../services/api';

type GroupBy = 'MONTH' | 'DAY' | 'YEAR';

export function MovementStatisticsScreen() {
  const { navigate, showToast, can } = useWms();

  const [groupBy, setGroupBy] = useState<GroupBy>('MONTH');
  const [fromDate, setFromDate] = useState('01/07/2026');
  const [toDate, setToDate] = useState('03/12/2026');
  const [appliedGroup, setAppliedGroup] = useState<GroupBy>('MONTH');

  const [backendRows, setBackendRows] = useState<Array<{ period: string; imported: number; exported: number }>>([]);
  const toIso = (date: string) => {
    const [day, month, year] = date.split('/');
    return `${year}-${month}-${day}`;
  };

  useEffect(() => {
    api.get<{ rows?: Array<{ period: string; imported: number; exported: number }> }>(`/statistics/movements?groupBy=${appliedGroup}&from=${toIso(fromDate)}&to=${toIso(toDate)}`)
      .then((response) => setBackendRows(response.rows ?? []))
      .catch((error) => showToast(error instanceof Error ? error.message : 'Không tải được thống kê nhập xuất.', 'error'));
  }, [appliedGroup, fromDate, toDate]);

  const series = useMemo<Array<{ label: string; shortLabel: string; importQty: number; exportQty: number }>>(() => {
    return backendRows.map((row) => ({
      label: row.period,
      shortLabel: row.period,
      importQty: row.imported,
      exportQty: row.exported,
    }));
  }, [appliedGroup, backendRows]);

  const totalImport = series.reduce((s, r) => s + r.importQty, 0);
  const totalExport = series.reduce((s, r) => s + r.exportQty, 0);
  const maxVal = Math.max(1, ...series.flatMap((r) => [r.importQty, r.exportQty]));

  return (
    <>
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
            Thống kê nhập - xuất
          </h1>
          <p className="text-[14px] text-on-surface-muted">
            Chỉ tính các giao dịch từ chứng từ đã hoàn tất / xác nhận trong kỳ:{' '}
            <strong>
              {fromDate} – {toDate}
            </strong>
            .
          </p>
        </div>
        {can('REPORT_EXPORT') && <button
          type="button"
          onClick={() => navigate('report-export')}
          className="whitespace-nowrap inline-flex items-center gap-2 px-4 py-2.5 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px] shrink-0"
        >
          <Download className="w-[18px] h-[18px]" />
          <span>Xuất báo cáo</span>
        </button>}
      </div>

      {/* Filters */}
      <section className="bg-surface-card border border-border rounded-md p-4 grid grid-cols-1 md:grid-cols-12 gap-4 items-end">
        <label className="md:col-span-3 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Nhóm theo kỳ</span>
          <select
            value={groupBy}
            onChange={(e) => setGroupBy(e.target.value as GroupBy)}
            className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
          >
            <option value="MONTH">Theo tháng (MONTH)</option>
            <option value="DAY">Theo ngày (DAY)</option>
            <option value="YEAR">Theo năm (YEAR)</option>
          </select>
        </label>
        <label className="md:col-span-3 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Từ ngày</span>
          <input
            type="text"
            value={fromDate}
            onChange={(e) => setFromDate(e.target.value)}
            className="px-3 py-2 rounded border border-border text-[14px] tabular-nums focus:outline-none focus:border-primary"
          />
        </label>
        <label className="md:col-span-3 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Đến ngày</span>
          <input
            type="text"
            value={toDate}
            onChange={(e) => setToDate(e.target.value)}
            className="px-3 py-2 rounded border border-border text-[14px] tabular-nums focus:outline-none focus:border-primary"
          />
        </label>
        <div className="md:col-span-3">
          <button
            type="button"
            onClick={() => setAppliedGroup(groupBy)}
            className="w-full px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
          >
            Áp dụng bộ lọc
          </button>
        </div>
      </section>

      {/* Summary Cards */}
      <section className="grid grid-cols-1 sm:grid-cols-2 gap-6">
        <div className="bg-surface-card border border-border rounded-md p-5 flex items-center justify-between">
          <div>
            <span className="text-[12px] font-medium text-on-surface-muted">
              Tổng số lượng nhập (Đã hoàn tất)
            </span>
            <p className="font-bold text-[36px] leading-[44px] text-primary tabular-nums mt-1">
              {formatVnNumber(totalImport)}
            </p>
          </div>
          <span className="w-12 h-12 rounded-md bg-primary-container text-on-primary-container flex items-center justify-center">
            <ArrowDownLeft className="w-6 h-6" />
          </span>
        </div>
        <div className="bg-surface-card border border-border rounded-md p-5 flex items-center justify-between">
          <div>
            <span className="text-[12px] font-medium text-on-surface-muted">
              Tổng số lượng xuất (Đã hoàn tất)
            </span>
            <p className="font-bold text-[36px] leading-[44px] text-on-info-container tabular-nums mt-1">
              {formatVnNumber(totalExport)}
            </p>
          </div>
          <span className="w-12 h-12 rounded-md bg-info-container text-on-info-container flex items-center justify-center">
            <ArrowUpRight className="w-6 h-6" />
          </span>
        </div>
      </section>

      {/* Combined Bar Chart */}
      <section className="bg-surface-card border border-border rounded-md p-5 flex flex-col gap-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="font-semibold text-[16px] text-on-surface">
            Biểu đồ so sánh nhập - xuất theo{' '}
            {appliedGroup === 'MONTH' ? 'tháng' : appliedGroup === 'DAY' ? 'ngày' : 'năm'}
          </h2>
          <div className="flex items-center gap-4 text-[12px] font-medium">
            <span className="flex items-center gap-1.5">
              <span className="w-3 h-3 rounded-sm bg-primary" /> Tổng nhập
            </span>
            <span className="flex items-center gap-1.5">
              <span className="w-3 h-3 rounded-sm bg-info" /> Tổng xuất
            </span>
          </div>
        </div>
        <div
          className="grid gap-4 items-end h-56 pt-4 border-b border-border pb-2"
          style={{ gridTemplateColumns: `repeat(${series.length}, minmax(0, 1fr))` }}
        >
          {series.map((row, idx) => {
            const impH = Math.max(8, Math.round((row.importQty / maxVal) * 100));
            const expH = Math.max(8, Math.round((row.exportQty / maxVal) * 100));
            const isLast = idx === series.length - 1;
            const shortLbl = row.shortLabel;
            return (
              <div key={row.label} className="flex flex-col items-center gap-2 h-full justify-end">
                <div className="flex items-end gap-1.5 h-44">
                  <div
                    className="w-6 bg-primary rounded-t transition-all hover:opacity-85"
                    style={{ height: `${impH}%` }}
                    title={`Nhập: ${formatVnNumber(row.importQty)}`}
                  />
                  <div
                    className="w-6 bg-info rounded-t transition-all hover:opacity-85"
                    style={{ height: `${expH}%` }}
                    title={`Xuất: ${formatVnNumber(row.exportQty)}`}
                  />
                </div>
                <span
                  className={`text-[11px] tabular-nums text-center ${
                    isLast ? 'text-on-surface font-semibold' : 'text-on-surface-muted font-medium'
                  }`}
                >
                  {shortLbl}
                </span>
              </div>
            );
          })}
        </div>
      </section>

      {/* Breakdown Table */}
      <section className="bg-surface-card border border-border rounded-md overflow-hidden">
        <table className="w-full text-left border-collapse">
          <thead className="bg-surface-subtle border-b border-border">
            <tr>
              <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                Kỳ thống kê
              </th>
              <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                Tổng nhập
              </th>
              <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                Tổng xuất
              </th>
            </tr>
          </thead>
          <tbody className="divide-y divide-border tabular-nums">
            {[...series].reverse().map((row) => (
              <tr key={row.label} className="hover:bg-surface">
                <td className="px-4 py-3 font-medium text-[14px]">{row.label}</td>
                <td className="px-4 py-3 text-right text-primary font-semibold text-[14px]">
                  {formatVnNumber(row.importQty)}
                </td>
                <td className="px-4 py-3 text-right text-on-info-container font-semibold text-[14px]">
                  {formatVnNumber(row.exportQty)}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </>
  );
}
