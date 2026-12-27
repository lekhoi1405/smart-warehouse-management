import React, { useMemo, useState } from 'react';
import { useWms } from '../context/WmsContext';
import { formatVnNumber } from '../data/seedData';
import { AlertStatus } from '../types/wms';

export function LowStockAlertsScreen() {
  const { alerts, products, updateAlertStatus, toggleAlertArchive, can } = useWms();

  const [codeQuery, setCodeQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState<'ALL' | AlertStatus>('ALL');
  const [archiveFilter, setArchiveFilter] = useState<'UNARCHIVED' | 'ARCHIVED' | 'ALL'>('UNARCHIVED');
  const [showResolved, setShowResolved] = useState(false);

  const canManage = can('ALERT_MANAGE');

  const counts = useMemo(() => {
    const unarchived = alerts.filter((a) => !a.archived);
    return {
      NEW: unarchived.filter((a) => a.status === 'NEW').length,
      READ: unarchived.filter((a) => a.status === 'READ').length,
      PROCESSING: unarchived.filter((a) => a.status === 'PROCESSING').length,
      RESOLVED: alerts.filter((a) => a.status === 'RESOLVED').length,
    };
  }, [alerts]);

  const filtered = useMemo(() => {
    const q = codeQuery.trim().toLowerCase();
    return alerts.filter((a) => {
      const prod = products.find((p) => p.id === a.productId);
      const matchCode =
        !q ||
        (prod?.code.toLowerCase().includes(q) ?? false) ||
        (prod?.name.toLowerCase().includes(q) ?? false);
      const matchStatus = statusFilter === 'ALL' || a.status === statusFilter;
      const matchArchive =
        archiveFilter === 'ALL' ||
        (archiveFilter === 'ARCHIVED' ? a.archived : !a.archived);
      const matchResolved = showResolved || statusFilter === 'RESOLVED' || a.status !== 'RESOLVED';
      return matchCode && matchStatus && matchArchive && matchResolved;
    });
  }, [alerts, products, codeQuery, statusFilter, archiveFilter, showResolved]);

  const statusMeta: Record<AlertStatus, { label: string; cls: string }> = {
    NEW: { label: 'Mới (NEW)', cls: 'bg-danger-container text-on-danger-container' },
    READ: { label: 'Đã đọc (READ)', cls: 'bg-warning-container text-on-warning-container' },
    PROCESSING: { label: 'Đang xử lý', cls: 'bg-info-container text-on-info-container' },
    RESOLVED: { label: 'Đã giải quyết', cls: 'bg-success-container text-on-success-container' },
  };

  return (
    <>
      <div>
        <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
          Cảnh báo tồn kho thấp
        </h1>
        <p className="text-[14px] text-on-surface-muted">
          Lưu ý: Đánh dấu đã đọc hoặc xử lý cảnh báo chỉ cập nhật trạng thái thông báo, không làm thay
          đổi số lượng tồn kho thực tế.
        </p>
      </div>

      {/* Summary Cards */}
      <section className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-surface-card border border-border rounded-md p-4">
          <span className="text-[12px] font-medium text-on-surface-muted">Cảnh báo mới (NEW)</span>
          <p className="font-bold text-[36px] leading-[44px] text-danger tabular-nums mt-1">
            {counts.NEW}
          </p>
        </div>
        <div className="bg-surface-card border border-border rounded-md p-4">
          <span className="text-[12px] font-medium text-on-surface-muted">Đã đọc (READ)</span>
          <p className="font-bold text-[36px] leading-[44px] text-on-warning-container tabular-nums mt-1">
            {counts.READ}
          </p>
        </div>
        <div className="bg-surface-card border border-border rounded-md p-4">
          <span className="text-[12px] font-medium text-on-surface-muted">
            Đang xử lý (PROCESSING)
          </span>
          <p className="font-bold text-[36px] leading-[44px] text-on-info-container tabular-nums mt-1">
            {counts.PROCESSING}
          </p>
        </div>
        <div className="bg-surface-card border border-border rounded-md p-4">
          <span className="text-[12px] font-medium text-on-surface-muted">
            Đã giải quyết (RESOLVED)
          </span>
          <p className="font-bold text-[36px] leading-[44px] text-on-success-container tabular-nums mt-1">
            {counts.RESOLVED}
          </p>
        </div>
      </section>

      {/* Filters */}
      <section className="bg-surface-card border border-border rounded-md p-4 grid grid-cols-1 md:grid-cols-12 gap-4 items-center">
        <label className="md:col-span-4 flex flex-col gap-1">
          <span className="text-[12px] font-medium text-on-surface">Mã sản phẩm</span>
          <input
            type="search"
            value={codeQuery}
            onChange={(e) => setCodeQuery(e.target.value)}
            placeholder="Lọc theo mã hoặc tên sản phẩm..."
            className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
          />
        </label>
        <label className="md:col-span-3 flex flex-col gap-1">
          <span className="text-[12px] font-medium text-on-surface">Trạng thái cảnh báo</span>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value as 'ALL' | AlertStatus)}
            className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
          >
            <option value="ALL">Tất cả trạng thái</option>
            <option value="NEW">Mới (NEW)</option>
            <option value="READ">Đã đọc (READ)</option>
            <option value="PROCESSING">Đang xử lý (PROCESSING)</option>
            <option value="RESOLVED">Đã giải quyết (RESOLVED)</option>
          </select>
        </label>
        <label className="md:col-span-3 flex flex-col gap-1">
          <span className="text-[12px] font-medium text-on-surface">Trạng thái lưu trữ</span>
          <select
            value={archiveFilter}
            onChange={(e) => setArchiveFilter(e.target.value as 'UNARCHIVED' | 'ARCHIVED' | 'ALL')}
            className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
          >
            <option value="UNARCHIVED">Chưa lưu trữ</option>
            <option value="ARCHIVED">Đã lưu trữ</option>
            <option value="ALL">Tất cả</option>
          </select>
        </label>
        <label className="md:col-span-2 flex items-center gap-2 pt-5 cursor-pointer">
          <input
            type="checkbox"
            checked={showResolved}
            onChange={(e) => setShowResolved(e.target.checked)}
            className="w-4 h-4 rounded border-border text-primary"
          />
          <span className="text-[13px] text-on-surface">Hiện đã giải quyết</span>
        </label>
      </section>

      {/* Alerts Table */}
      <section className="bg-surface-card border border-border rounded-md overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead className="bg-surface-subtle border-b border-border">
              <tr>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">Mã SP</th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Tên sản phẩm
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  SL lúc cảnh báo
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Ngưỡng lúc CB
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  SL hiện tại
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Trạng thái
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Thời gian tạo
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Lưu trữ
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Thao tác
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {filtered.length === 0 ? (
                <tr>
                  <td colSpan={9} className="px-4 py-10 text-center text-[14px] text-on-surface-muted">
                    Không có cảnh báo nào phù hợp với bộ lọc.
                  </td>
                </tr>
              ) : (
                filtered.map((a) => {
                  const prod = products.find((p) => p.id === a.productId);
                  const meta = statusMeta[a.status];
                  const currQty = prod?.quantityOnHand ?? 0;
                  return (
                    <tr key={a.id} className="hover:bg-surface">
                      <td className="px-4 py-3.5 font-mono text-[13px]">{prod?.code ?? '—'}</td>
                      <td className="px-4 py-3.5 text-[14px] font-medium">{prod?.name ?? '—'}</td>
                      <td className="px-4 py-3.5 text-right tabular-nums text-on-warning-container font-semibold">
                        {formatVnNumber(a.qtyAtAlert)}
                      </td>
                      <td className="px-4 py-3.5 text-right tabular-nums text-on-surface-muted">
                        {formatVnNumber(a.thresholdAtAlert)}
                      </td>
                      <td
                        className={`px-4 py-3.5 text-right tabular-nums font-bold ${
                          currQty === 0
                            ? 'text-danger'
                            : currQty < (prod?.minThreshold ?? 0)
                            ? 'text-on-warning-container'
                            : 'text-on-success-container'
                        }`}
                      >
                        {formatVnNumber(currQty)}
                      </td>
                      <td className="px-4 py-3.5">
                        <span className={`px-2.5 py-1 whitespace-nowrap rounded font-semibold text-[11px] ${meta.cls}`}>
                          {meta.label}
                        </span>
                      </td>
                      <td className="px-4 py-3.5 text-[13px] tabular-nums text-on-surface-muted">
                        {a.createdAt}
                      </td>
                      <td className="px-4 py-3.5 text-[13px] text-on-surface-muted">
                        {a.archived ? 'Đã lưu trữ' : 'Chưa lưu trữ'}
                      </td>
                      <td className="px-4 py-3.5 text-right space-x-1.5 whitespace-nowrap">
                        {canManage ? (
                          <>
                            {a.status === 'NEW' && (
                              <button
                                type="button"
                                onClick={() => updateAlertStatus(a.id, 'READ')}
                                className="px-2.5 py-1 rounded border border-border hover:bg-surface-subtle font-medium text-[12px]"
                              >
                                Đánh dấu đã đọc
                              </button>
                            )}
                            {a.status === 'READ' && (
                              <button
                                type="button"
                                onClick={() => updateAlertStatus(a.id, 'NEW')}
                                className="px-2.5 py-1 rounded border border-border hover:bg-surface-subtle font-medium text-[12px]"
                              >
                                Đánh dấu chưa đọc
                              </button>
                            )}
                            {(a.status === 'NEW' || a.status === 'READ') && (
                              <button
                                type="button"
                                onClick={() => updateAlertStatus(a.id, 'PROCESSING')}
                                className="px-2.5 py-1 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[12px]"
                              >
                                Bắt đầu xử lý
                              </button>
                            )}
                            {a.status === 'PROCESSING' && (
                              <button
                                type="button"
                                onClick={() => updateAlertStatus(a.id, 'RESOLVED')}
                                className="px-2.5 py-1 rounded bg-success text-on-success hover:opacity-90 font-medium text-[12px]"
                              >
                                Đánh dấu đã giải quyết
                              </button>
                            )}
                            <button
                              type="button"
                              onClick={() => toggleAlertArchive(a.id)}
                              className="px-2.5 py-1 rounded border border-border hover:bg-surface-subtle font-medium text-[12px]"
                            >
                              {a.archived ? 'Bỏ lưu trữ' : 'Lưu trữ'}
                            </button>
                          </>
                        ) : (
                          <span className="text-[12px] text-on-surface-muted">Chỉ xem</span>
                        )}
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>
      </section>
    </>
  );
}
