import React, { useMemo } from 'react';
import {
  AlertTriangle,
  Boxes,
  ClipboardCheck,
  Clock,
  FilePlus2,
  Package,
  PackageSearch,
  Send,
} from 'lucide-react';
import { useWms } from '../context/WmsContext';
import {
  formatVnNumber,
  getStockLevel,
} from '../data/seedData';

export function DashboardScreen() {
  const {
    currentUser,
    products,
    stockDocuments,
    alerts,
    transactions,
    navigate,
    can,
  } = useWms();

  const activeProducts = useMemo(
    () => products.filter((p) => p.status === 'ACTIVE'),
    [products]
  );

  const totalUnits = useMemo(
    () => activeProducts.reduce((sum, p) => sum + p.quantityOnHand, 0),
    [activeProducts]
  );

  const stockCounts = useMemo(() => {
    let normal = 0;
    let low = 0;
    let out = 0;
    activeProducts.forEach((p) => {
      const lvl = getStockLevel(p);
      if (lvl === 'NORMAL') normal++;
      else if (lvl === 'LOW') low++;
      else out++;
    });
    const total = Math.max(1, activeProducts.length);
    return {
      normal,
      low,
      out,
      total: activeProducts.length,
      normalPct: ((normal / total) * 100).toFixed(1).replace('.', ','),
      lowPct: ((low / total) * 100).toFixed(1).replace('.', ','),
      outPct: ((out / total) * 100).toFixed(1).replace('.', ','),
      normalW: (normal / total) * 100,
      lowW: (low / total) * 100,
      outW: (out / total) * 100,
    };
  }, [activeProducts]);

  const pendingDocs = useMemo(() => {
    const pending = stockDocuments.filter(
      (d) => d.status === 'PENDING_CHECK' || d.status === 'DRAFT'
    );
    const imp = pending.filter((d) => d.type === 'IMPORT').length;
    const exp = pending.filter((d) => d.type === 'EXPORT').length;
    return { total: pending.length, imp, exp };
  }, [stockDocuments]);

  const movementSeries = useMemo(() => {
    const today = new Date();
    return Array.from({ length: 7 }, (_, index) => {
      const date = new Date(today);
      date.setDate(today.getDate() - (6 - index));
      const isoDate = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
      const dayTransactions = transactions.filter((tx) => tx.isoDate === isoDate);
      return {
        isoDate,
        label: `${String(date.getDate()).padStart(2, '0')}/${String(date.getMonth() + 1).padStart(2, '0')}`,
        importQty: dayTransactions.filter((tx) => tx.sourceType === 'IMPORT').reduce((sum, tx) => sum + Math.abs(tx.delta), 0),
        exportQty: dayTransactions.filter((tx) => tx.sourceType === 'EXPORT').reduce((sum, tx) => sum + Math.abs(tx.delta), 0),
      };
    });
  }, [transactions]);

  const maxMovement = useMemo(
    () => Math.max(1, ...movementSeries.flatMap((d) => [d.importQty, d.exportQty])),
    [movementSeries]
  );

  const total7dImport = movementSeries.reduce((s, d) => s + d.importQty, 0);
  const total7dExport = movementSeries.reduce((s, d) => s + d.exportQty, 0);

  const recentAlerts = useMemo(
    () =>
      alerts
        .filter((a) => !a.archived && a.status !== 'RESOLVED')
        .slice(0, 4)
        .map((a) => ({
          alert: a,
          product: products.find((p) => p.id === a.productId),
        })),
    [alerts, products]
  );

  const recentDocs = useMemo(() => stockDocuments.slice(0, 4), [stockDocuments]);

  return (
    <>
      {/* Greeting Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
            Xin chào, {currentUser?.fullName ?? 'Nguyễn Minh Tuấn'}
          </h1>
          <p className="text-[14px] text-on-surface-muted">
            Tình hình hoạt động kho hàng • Ngày 03/12/2026
          </p>
        </div>
        {can('STOCK_DOCUMENT_WRITE') && (
          <div className="flex items-center gap-3 shrink-0">
            <button
              type="button"
              onClick={() => navigate('stock-document-form', { docType: 'IMPORT' })}
              className="whitespace-nowrap inline-flex items-center gap-2 px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px] transition-colors"
            >
              <FilePlus2 className="w-[18px] h-[18px]" />
              <span>Lập phiếu nhập</span>
            </button>
            <button
              type="button"
              onClick={() => navigate('stock-document-form', { docType: 'EXPORT' })}
              className="whitespace-nowrap inline-flex items-center gap-2 px-4 py-2 rounded bg-surface-card border border-border text-on-surface hover:bg-surface-subtle font-medium text-[14px] transition-colors"
            >
              <Send className="w-[18px] h-[18px]" />
              <span>Lập phiếu xuất</span>
            </button>
          </div>
        )}
      </div>

      {can('INVENTORY_VIEW') && <>
      {/* 4 Summary KPI Cards */}
      <section className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-6" aria-label="Chỉ số tổng quan">
        <article className="bg-surface-card border border-border rounded-md p-5 flex flex-col gap-3">
          <header className="flex items-center justify-between">
            <span className="text-[12px] font-medium text-on-surface-muted">Tổng sản phẩm</span>
            <span className="w-9 h-9 rounded bg-primary-container text-on-primary-container flex items-center justify-center">
              <Boxes className="w-5 h-5" />
            </span>
          </header>
          <div className="flex items-baseline justify-between gap-2">
            <p className="font-bold text-[36px] leading-[44px] tracking-tight text-on-surface tabular-nums">
              {formatVnNumber(activeProducts.length)}
            </p>
            <span className="text-[13px] text-on-surface-muted">Danh mục đang theo dõi</span>
          </div>
        </article>

        <article className="bg-surface-card border border-border rounded-md p-5 flex flex-col gap-3">
          <header className="flex items-center justify-between">
            <span className="text-[12px] font-medium text-on-surface-muted">Tổng số lượng tồn kho</span>
            <span className="w-9 h-9 rounded bg-success-container text-on-success-container flex items-center justify-center">
              <Package className="w-5 h-5" />
            </span>
          </header>
          <div className="flex items-baseline justify-between gap-2">
            <p className="font-bold text-[36px] leading-[44px] tracking-tight text-on-surface tabular-nums">
              {formatVnNumber(totalUnits)}
            </p>
            <span className="text-[13px] text-on-success-container font-medium">Đơn vị lưu kho</span>
          </div>
        </article>

        <article className="bg-surface-card border border-border rounded-md p-5 flex flex-col gap-3">
          <header className="flex items-center justify-between">
            <span className="text-[12px] font-medium text-on-surface-muted">Sản phẩm tồn kho thấp</span>
            <span className="w-9 h-9 rounded bg-warning-container text-on-warning-container flex items-center justify-center">
              <AlertTriangle className="w-5 h-5" />
            </span>
          </header>
          <div className="flex items-baseline justify-between gap-2">
            <p className="font-bold text-[36px] leading-[44px] tracking-tight text-on-warning-container tabular-nums">
              {formatVnNumber(stockCounts.low)}
            </p>
            <span className="text-[13px] text-danger font-medium tabular-nums">
              {stockCounts.out} sản phẩm hết hàng
            </span>
          </div>
        </article>

        <article className="bg-surface-card border border-border rounded-md p-5 flex flex-col gap-3">
          <header className="flex items-center justify-between">
            <span className="text-[12px] font-medium text-on-surface-muted">Phiếu đang chờ xử lý</span>
            <span className="w-9 h-9 rounded bg-info-container text-on-info-container flex items-center justify-center">
              <Clock className="w-5 h-5" />
            </span>
          </header>
          <div className="flex items-baseline justify-between gap-2">
            <p className="font-bold text-[36px] leading-[44px] tracking-tight text-on-surface tabular-nums">
              {formatVnNumber(pendingDocs.total)}
            </p>
            <span className="text-[13px] text-on-surface-muted tabular-nums">
              {pendingDocs.imp} nhập kho • {pendingDocs.exp} xuất kho
            </span>
          </div>
        </article>
      </section>
      </>}

      {/* Inventory Distribution & Stock Movement */}
      {can('INVENTORY_VIEW') && <>
      <section className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-5 bg-surface-card border border-border rounded-md p-5 flex flex-col justify-between gap-5">
          <div className="flex items-center justify-between gap-2">
            <div>
              <h2 className="font-semibold text-[16px] text-on-surface">Phân bố trạng thái tồn kho</h2>
              <p className="text-[13px] text-on-surface-muted">
                Tổng hợp trên {stockCounts.total} sản phẩm hiện hành
              </p>
            </div>
            <button
              type="button"
              onClick={() => navigate('inventory')}
              className="text-[12px] font-medium text-primary hover:underline whitespace-nowrap"
            >
              Xem tồn kho
            </button>
          </div>

          <div className="w-full h-4 rounded bg-surface-subtle overflow-hidden flex">
            <div
              className="bg-success h-full transition-all"
              style={{ width: `${stockCounts.normalW}%` }}
              title={`Bình thường: ${stockCounts.normal}`}
            />
            <div
              className="bg-warning h-full transition-all"
              style={{ width: `${stockCounts.lowW}%` }}
              title={`Tồn kho thấp: ${stockCounts.low}`}
            />
            <div
              className="bg-danger h-full transition-all"
              style={{ width: `${stockCounts.outW}%` }}
              title={`Hết hàng: ${stockCounts.out}`}
            />
          </div>

          <div className="flex flex-col gap-3">
            <div className="flex items-center justify-between p-3 rounded bg-surface border border-border">
              <span className="text-[14px] font-medium text-on-surface">Bình thường (NORMAL)</span>
              <span className="text-[14px] font-medium text-on-success-container tabular-nums">
                {stockCounts.normal} sản phẩm ({stockCounts.normalPct}%)
              </span>
            </div>
            <div className="flex items-center justify-between p-3 rounded bg-surface border border-border">
              <span className="text-[14px] font-medium text-on-surface">Tồn kho thấp (LOW)</span>
              <span className="text-[14px] font-medium text-on-warning-container tabular-nums">
                {stockCounts.low} sản phẩm ({stockCounts.lowPct}%)
              </span>
            </div>
            <div className="flex items-center justify-between p-3 rounded bg-surface border border-border">
              <span className="text-[14px] font-medium text-on-surface">Hết hàng (OUT_OF_STOCK)</span>
              <span className="text-[14px] font-medium text-danger tabular-nums">
                {stockCounts.out} sản phẩm ({stockCounts.outPct}%)
              </span>
            </div>
          </div>
        </div>

        <div className="lg:col-span-7 bg-surface-card border border-border rounded-md p-5 flex flex-col justify-between gap-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="font-semibold text-[16px] text-on-surface">Biến động nhập - xuất kho</h2>
              <p className="text-[13px] text-on-surface-muted">
                Số lượng hàng hóa theo chứng từ đã hoàn tất (7 ngày qua)
              </p>
            </div>
            <div className="flex items-center gap-4 text-[12px] font-medium text-on-surface">
              <span className="inline-flex items-center gap-1.5">
                <span className="w-3 h-3 rounded-sm bg-primary" /> Nhập kho
              </span>
              <span className="inline-flex items-center gap-1.5">
                <span className="w-3 h-3 rounded-sm bg-info" /> Xuất kho
              </span>
            </div>
          </div>

          <div className="grid grid-cols-7 gap-3 items-end h-48 pt-4 border-b border-border pb-2">
            {movementSeries.map((day, idx) => {
              const impH = Math.max(8, Math.round((day.importQty / maxMovement) * 100));
              const expH = Math.max(8, Math.round((day.exportQty / maxMovement) * 100));
              const isLast = idx === movementSeries.length - 1;
              return (
                <div key={day.label} className="flex flex-col items-center gap-2 h-full justify-end group">
                  <div className="flex items-end gap-1 w-full justify-center h-36">
                    <div
                      className="w-4 bg-primary rounded-t transition-all hover:opacity-85"
                      style={{ height: `${impH}%` }}
                      title={`Nhập (${day.label}): ${formatVnNumber(day.importQty)}`}
                    />
                    <div
                      className="w-4 bg-info rounded-t transition-all hover:opacity-85"
                      style={{ height: `${expH}%` }}
                      title={`Xuất (${day.label}): ${formatVnNumber(day.exportQty)}`}
                    />
                  </div>
                  <span
                    className={`text-[11px] tabular-nums ${
                      isLast ? 'text-on-surface font-semibold' : 'text-on-surface-muted font-medium'
                    }`}
                  >
                    {day.label}
                  </span>
                </div>
              );
            })}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 text-[13px]">
            <span className="text-on-surface-muted">
              Tổng 7 ngày: <strong className="text-on-surface tabular-nums">{formatVnNumber(total7dImport)}</strong> nhập •{' '}
              <strong className="text-on-surface tabular-nums">{formatVnNumber(total7dExport)}</strong> xuất
            </span>
            {can('STATISTICS_VIEW') && (
              <button
                type="button"
                onClick={() => navigate('movement-statistics')}
                className="text-[12px] font-medium text-primary hover:underline whitespace-nowrap"
              >
                Xem thống kê chi tiết
              </button>
            )}
          </div>
        </div>
      </section>
      </>}

      {/* Quick Actions */}
      {(can('STOCK_DOCUMENT_WRITE') || can('INVENTORY_VIEW') || can('STOCKTAKE_WRITE')) && <>
      <section className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4" aria-label="Thao tác nhanh">
        {can('STOCK_DOCUMENT_WRITE') && <>
        <button
          type="button"
          onClick={() => navigate('stock-document-form', { docType: 'IMPORT' })}
          className="text-left bg-surface-card border border-border rounded-md p-4 flex items-center gap-3.5 hover:border-primary transition-colors"
        >
          <span className="w-10 h-10 rounded bg-primary-container text-on-primary-container flex items-center justify-center shrink-0">
            <FilePlus2 className="w-5 h-5" />
          </span>
          <div>
            <h3 className="text-[14px] font-medium text-on-surface">Lập phiếu nhập</h3>
            <p className="text-[13px] text-on-surface-muted">Nhập hàng từ nhà cung cấp</p>
          </div>
        </button>

        <button
          type="button"
          onClick={() => navigate('stock-document-form', { docType: 'EXPORT' })}
          className="text-left bg-surface-card border border-border rounded-md p-4 flex items-center gap-3.5 hover:border-primary transition-colors"
        >
          <span className="w-10 h-10 rounded bg-info-container text-on-info-container flex items-center justify-center shrink-0">
            <Send className="w-5 h-5" />
          </span>
          <div>
            <h3 className="text-[14px] font-medium text-on-surface">Lập phiếu xuất</h3>
            <p className="text-[13px] text-on-surface-muted">Xuất kho theo nhu cầu nội bộ</p>
          </div>
        </button>
        </>}

        {can('INVENTORY_VIEW') && (
        <button
          type="button"
          onClick={() => navigate('inventory')}
          className="text-left bg-surface-card border border-border rounded-md p-4 flex items-center gap-3.5 hover:border-primary transition-colors"
        >
          <span className="w-10 h-10 rounded bg-success-container text-on-success-container flex items-center justify-center shrink-0">
            <PackageSearch className="w-5 h-5" />
          </span>
          <div>
            <h3 className="text-[14px] font-medium text-on-surface">Tra cứu tồn kho</h3>
            <p className="text-[13px] text-on-surface-muted">Kiểm tra số lượng khả dụng</p>
          </div>
        </button>
        )}

        {can('STOCKTAKE_WRITE') && (
        <button
          type="button"
          onClick={() => navigate('stocktake-form')}
          className="text-left bg-surface-card border border-border rounded-md p-4 flex items-center gap-3.5 hover:border-primary transition-colors"
        >
          <span className="w-10 h-10 rounded bg-warning-container text-on-warning-container flex items-center justify-center shrink-0">
            <ClipboardCheck className="w-5 h-5" />
          </span>
          <div>
            <h3 className="text-[14px] font-medium text-on-surface">Tạo phiếu kiểm kê</h3>
            <p className="text-[13px] text-on-surface-muted">Đối chiếu thực tế và hệ thống</p>
          </div>
        </button>
        )}
      </section>
      </>}

      {/* Low Stock Alerts & Recent Documents */}
      {(can('ALERT_VIEW') || can('STOCK_DOCUMENT_WRITE')) && <>
      <section className="grid grid-cols-1 xl:grid-cols-12 gap-6">
        {can('ALERT_VIEW') && <div className={`${can('STOCK_DOCUMENT_WRITE') ? 'xl:col-span-5' : 'xl:col-span-12'} bg-surface-card border border-border rounded-md overflow-hidden flex flex-col`}>
          <div className="px-5 py-4 border-b border-border flex items-center justify-between">
            <h2 className="font-semibold text-[16px] text-on-surface">Cảnh báo tồn kho gần đây</h2>
            <button
              type="button"
              onClick={() => navigate('low-stock-alerts')}
              className="text-[12px] font-medium text-primary hover:underline whitespace-nowrap"
            >
              Xem tất cả
            </button>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead className="bg-surface-subtle border-b border-border">
                <tr>
                  <th className="px-4 py-2.5 text-[12px] font-medium text-on-surface-muted">Mã SP</th>
                  <th className="px-4 py-2.5 text-[12px] font-medium text-on-surface-muted">Tên sản phẩm</th>
                  <th className="px-4 py-2.5 text-[12px] font-medium text-on-surface-muted text-right">
                    Hiện tại / Ngưỡng
                  </th>
                  <th className="px-4 py-2.5 text-[12px] font-medium text-on-surface-muted">Trạng thái</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {recentAlerts.length === 0 ? (
                  <tr>
                    <td colSpan={4} className="px-4 py-6 text-center text-[13px] text-on-surface-muted">
                      Không có cảnh báo tồn kho đang mở.
                    </td>
                  </tr>
                ) : (
                  recentAlerts.map(({ alert, product }) => {
                    if (!product) return null;
                    const badge =
                      alert.status === 'NEW'
                        ? 'bg-danger-container text-on-danger-container'
                        : alert.status === 'READ'
                        ? 'bg-warning-container text-on-warning-container'
                        : 'bg-info-container text-on-info-container';
                    const label =
                      alert.status === 'NEW'
                        ? 'Mới'
                        : alert.status === 'READ'
                        ? 'Đã đọc'
                        : 'Đang xử lý';
                    return (
                      <tr key={alert.id} className="hover:bg-surface">
                        <td className="px-4 py-3 font-mono text-[13px] text-on-surface">{product.code}</td>
                        <td className="px-4 py-3 text-[13px] text-on-surface">{product.name}</td>
                        <td className="px-4 py-3 text-[13px] text-right tabular-nums">
                          <span
                            className={`font-semibold ${
                              product.quantityOnHand === 0 ? 'text-danger' : 'text-on-warning-container'
                            }`}
                          >
                            {formatVnNumber(product.quantityOnHand)}
                          </span>{' '}
                          / {formatVnNumber(product.minThreshold)}
                        </td>
                        <td className="px-4 py-3">
                          <span className={`px-2 py-0.5 whitespace-nowrap rounded text-[11px] font-semibold ${badge}`}>
                            {label}
                          </span>
                        </td>
                      </tr>
                    );
                  })
                )}
              </tbody>
            </table>
          </div>
        </div>}

        {can('STOCK_DOCUMENT_WRITE') && <div className={`${can('ALERT_VIEW') ? 'xl:col-span-7' : 'xl:col-span-12'} bg-surface-card border border-border rounded-md overflow-hidden flex flex-col`}>
          <div className="px-5 py-4 border-b border-border flex items-center justify-between">
            <h2 className="font-semibold text-[16px] text-on-surface">Chứng từ nhập / xuất gần đây</h2>
            <button
              type="button"
              onClick={() => navigate('stock-documents')}
              className="text-[12px] font-medium text-primary hover:underline whitespace-nowrap"
            >
              Xem tất cả
            </button>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead className="bg-surface-subtle border-b border-border">
                <tr>
                  <th className="px-4 py-2.5 text-[12px] font-medium text-on-surface-muted">Mã chứng từ</th>
                  <th className="px-4 py-2.5 text-[12px] font-medium text-on-surface-muted">Loại</th>
                  <th className="px-4 py-2.5 text-[12px] font-medium text-on-surface-muted">Ngày chứng từ</th>
                  <th className="px-4 py-2.5 text-[12px] font-medium text-on-surface-muted">Người tạo</th>
                  <th className="px-4 py-2.5 text-[12px] font-medium text-on-surface-muted">Trạng thái</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {recentDocs.map((doc) => {
                  const statusMap: Record<string, { label: string; cls: string }> = {
                    DRAFT: { label: 'Bản nháp', cls: 'bg-surface-subtle text-on-surface-muted' },
                    PENDING_CHECK: {
                      label: 'Chờ xác nhận',
                      cls: 'bg-warning-container text-on-warning-container',
                    },
                    RECORDED: { label: 'Đã ghi nhận', cls: 'bg-info-container text-on-info-container' },
                    COMPLETED: {
                      label: 'Hoàn tất',
                      cls: 'bg-success-container text-on-success-container',
                    },
                    CANCELLED: { label: 'Đã hủy', cls: 'bg-danger-container text-on-danger-container' },
                  };
                  const st = statusMap[doc.status];
                  return (
                    <tr key={doc.id} className="hover:bg-surface">
                      <td className="px-4 py-3 font-mono text-[13px] text-primary">
                        <button
                          type="button"
                          onClick={() => navigate('stock-document-detail', { docId: doc.id })}
                          className="hover:underline font-medium"
                        >
                          {doc.code}
                        </button>
                      </td>
                      <td className="px-4 py-3 text-[13px] text-on-surface">
                        {doc.type === 'IMPORT' ? 'Nhập kho' : 'Xuất kho'}
                      </td>
                      <td className="px-4 py-3 text-[13px] text-on-surface tabular-nums">{doc.date}</td>
                      <td className="px-4 py-3 text-[13px] text-on-surface">{doc.createdBy}</td>
                      <td className="px-4 py-3">
                        <span className={`px-2.5 py-0.5 whitespace-nowrap rounded text-[12px] font-medium ${st.cls}`}>
                          {st.label}
                        </span>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>}
      </section>
      </>}
    </>
  );
}
