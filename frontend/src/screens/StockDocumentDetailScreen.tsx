import React, { useMemo, useState } from 'react';
import { AlertTriangle, ArrowLeft, CheckCircle2 } from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { formatVnNumber } from '../data/seedData';
import { StockDocumentStatus } from '../types/wms';

type PendingAction = 'confirm' | 'return' | 'cancel' | null;

export function StockDocumentDetailScreen() {
  const {
    stockDocuments,
    suppliers,
    products,
    screenParams,
    navigate,
    confirmStockDocument,
    returnDocToDraft,
    cancelStockDocument,
    can,
    showToast,
  } = useWms();

  const doc = useMemo(
    () =>
      stockDocuments.find((d) => d.id === screenParams.docId) ?? stockDocuments[0],
    [stockDocuments, screenParams.docId]
  );

  const [pendingAction, setPendingAction] = useState<PendingAction>(null);

  if (!doc) {
    return (
      <div className="bg-surface-card border border-border rounded-md p-6">
        <p className="text-[14px] text-on-surface-muted">Không tìm thấy chứng từ.</p>
      </div>
    );
  }

  const supplier = doc.supplierId ? suppliers.find((s) => s.id === doc.supplierId) : undefined;
  const canApprove = can('STOCK_DOCUMENT_APPROVE');
  const canWrite = can('STOCK_DOCUMENT_WRITE');

  const statusMeta: Record<StockDocumentStatus, { label: string; cls: string }> = {
    DRAFT: { label: 'Bản nháp (DRAFT)', cls: 'bg-surface-subtle text-on-surface-muted' },
    PENDING_CHECK: {
      label: 'Chờ xác nhận (PENDING_CHECK)',
      cls: 'bg-warning-container text-on-warning-container',
    },
    RECORDED: { label: 'Đã ghi nhận (RECORDED)', cls: 'bg-info-container text-on-info-container' },
    COMPLETED: {
      label: 'Hoàn tất (COMPLETED)',
      cls: 'bg-success-container text-on-success-container',
    },
    CANCELLED: {
      label: 'Đã hủy (CANCELLED)',
      cls: 'bg-danger-container text-on-danger-container',
    },
  };

  const st = statusMeta[doc.status];

  const handleApplyAction = async () => {
    if (pendingAction === 'confirm') {
      const res = await confirmStockDocument(doc.id);
      if (!res.ok && res.error) {
        showToast(res.error, 'error');
      }
    } else if (pendingAction === 'return') {
      returnDocToDraft(doc.id);
    } else if (pendingAction === 'cancel') {
      cancelStockDocument(doc.id);
    }
    setPendingAction(null);
  };

  return (
    <div className="flex flex-col gap-6 max-w-6xl">
      {/* Top Back Bar */}
      <div className="flex items-center gap-3">
        <button
          type="button"
          onClick={() => navigate('stock-documents')}
          className="inline-flex items-center gap-1.5 text-[13px] font-medium text-on-surface-muted hover:text-primary"
        >
          <ArrowLeft className="w-4 h-4" />
          <span>Quay lại danh sách chứng từ</span>
        </button>
      </div>

      {/* Document Header */}
      <div className="bg-surface-card border border-border rounded-md p-5 flex flex-col md:flex-row md:items-center justify-between gap-4">
        <div className="flex flex-col gap-1.5">
          <div className="flex flex-wrap items-center gap-3">
            <h1 className="font-mono font-bold text-[24px] leading-8 text-on-surface">
              {doc.code}
            </h1>
            <span
              className={`px-2.5 py-0.5 rounded font-semibold text-[11px] ${
                doc.type === 'IMPORT'
                  ? 'bg-primary-container text-on-primary-container'
                  : 'bg-info-container text-on-info-container'
              }`}
            >
              {doc.type}
            </span>
            <span className={`px-2.5 py-1 whitespace-nowrap rounded font-medium text-[12px] ${st.cls}`}>
              {st.label}
            </span>
          </div>
          <p className="text-[13px] text-on-surface-muted">
            Ngày chứng từ: <strong className="text-on-surface tabular-nums">{doc.date}</strong> • Người
            tạo: <strong className="text-on-surface">{doc.createdBy}</strong>
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          {doc.status === 'DRAFT' && canWrite && (
            <>
              <button
                type="button"
                onClick={() => navigate('stock-document-form', { docId: doc.id, docType: doc.type })}
                className="px-3.5 py-2 rounded border border-border bg-surface-card hover:bg-surface-subtle font-medium text-[13px]"
              >
                Sửa bản nháp
              </button>
              <button
                type="button"
                onClick={() => setPendingAction('cancel')}
                className="px-3.5 py-2 rounded border border-danger/30 text-danger hover:bg-danger-container font-medium text-[13px]"
              >
                Hủy chứng từ
              </button>
              {canApprove && (
                <button
                  type="button"
                  onClick={() => setPendingAction('confirm')}
                  className="px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
                >
                  Xác nhận hoàn tất
                </button>
              )}
            </>
          )}

          {(doc.status === 'PENDING_CHECK' || doc.status === 'RECORDED') && canApprove && (
            <>
              <button
                type="button"
                onClick={() => setPendingAction('return')}
                className="px-3.5 py-2 rounded border border-border bg-surface-card hover:bg-surface-subtle font-medium text-[13px]"
              >
                Trả về bản nháp
              </button>
              <button
                type="button"
                onClick={() => setPendingAction('cancel')}
                className="px-3.5 py-2 rounded border border-danger/30 text-danger hover:bg-danger-container font-medium text-[13px]"
              >
                Hủy chứng từ
              </button>
              <button
                type="button"
                onClick={() => setPendingAction('confirm')}
                className="px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
              >
                Xác nhận hoàn tất
              </button>
            </>
          )}

          {doc.status === 'COMPLETED' && (
            <button
              type="button"
              onClick={() => navigate('inventory')}
              className="px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
            >
              Xem tồn kho đã cập nhật
            </button>
          )}
        </div>
      </div>

      {/* Supplier & Notes */}
      <section className="bg-surface-card border border-border rounded-md p-5 grid grid-cols-1 md:grid-cols-3 gap-5">
        {doc.type === 'IMPORT' ? (
          <>
            <div>
              <span className="text-[11px] font-semibold text-on-surface-muted uppercase">
                Nhà cung cấp
              </span>
              <p className="text-[14px] font-medium text-on-surface mt-1">
                {supplier?.name ?? 'Không xác định'}
              </p>
              <p className="text-[13px] text-on-surface-muted">
                Mã: {supplier?.code ?? '—'} • SĐT: {supplier?.phone ?? '—'}
              </p>
            </div>
            <div>
              <span className="text-[11px] font-semibold text-on-surface-muted uppercase">
                Người liên hệ
              </span>
              <p className="text-[14px] text-on-surface mt-1">{supplier?.contactName ?? '—'}</p>
              <p className="text-[13px] text-on-surface-muted">{supplier?.address ?? '—'}</p>
            </div>
          </>
        ) : (
          <div className="md:col-span-2">
            <span className="text-[11px] font-semibold text-on-surface-muted uppercase">
              Mục đích xuất kho
            </span>
            <p className="text-[14px] font-medium text-on-surface mt-1">Xuất kho sử dụng nội bộ</p>
            <p className="text-[13px] text-on-surface-muted">
              Không gắn nhà cung cấp đối với chứng từ xuất kho.
            </p>
          </div>
        )}
        <div>
          <span className="text-[11px] font-semibold text-on-surface-muted uppercase">
            Ghi chú chứng từ
          </span>
          <p className="text-[14px] text-on-surface mt-1">{doc.note || 'Không có ghi chú'}</p>
        </div>
      </section>

      {/* Product Detail Rows */}
      <section className="bg-surface-card border border-border rounded-md overflow-hidden">
        <div className="px-5 py-4 border-b border-border">
          <h2 className="font-semibold text-[16px] text-on-surface">
            {doc.type === 'IMPORT' ? 'Danh sách hàng hóa nhập kho' : 'Danh sách hàng hóa xuất kho'}
          </h2>
        </div>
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
                  {doc.type === 'IMPORT' ? 'Số lượng nhập' : 'Số lượng xuất'}
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {doc.lines.map((line) => {
                const prod = products.find((p) => p.id === line.productId);
                return (
                  <tr key={line.productId}>
                    <td className="px-4 py-3.5 font-mono text-[13px] text-on-surface">
                      {prod?.code ?? '—'}
                    </td>
                    <td className="px-4 py-3.5 text-[14px] font-medium text-on-surface">
                      {prod?.name ?? 'Sản phẩm'}
                    </td>
                    <td className="px-4 py-3.5 text-[14px] text-on-surface">{prod?.unit ?? '—'}</td>
                    <td className="px-4 py-3.5 text-[14px] text-right font-semibold tabular-nums">
                      {doc.type === 'IMPORT' ? '+' : '-'}
                      {formatVnNumber(line.quantity)}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </section>

      {/* Inventory Impact Preview */}
      {doc.status !== 'CANCELLED' && (
        <section className="bg-surface-card border border-success/40 rounded-md overflow-hidden">
          <div className="px-5 py-3.5 bg-success-container/50 border-b border-success/30 flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2 text-on-success-container">
              <CheckCircle2 className="w-5 h-5" />
              <h2 className="font-semibold text-[16px]">
                {doc.status === 'COMPLETED'
                  ? 'Tác động tồn kho đã ghi nhận (InventoryTransaction)'
                  : 'Xem trước tác động tồn kho (InventoryTransaction)'}
              </h2>
            </div>
            <span className="text-[13px] text-on-success-container">
              {doc.status === 'COMPLETED'
                ? 'Đã cập nhật vào tồn kho chính thức'
                : 'Cập nhật ngay khi xác nhận chứng từ'}
            </span>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead className="bg-surface-subtle border-b border-border">
                <tr>
                  <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                    Mã sản phẩm
                  </th>
                  <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                    {doc.status === 'COMPLETED' ? 'Tồn kho hiện tại' : 'Tồn kho trước'}
                  </th>
                  <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                    Thay đổi
                  </th>
                  <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                    {doc.status === 'COMPLETED' ? 'Đã áp dụng' : 'Tồn kho sau xác nhận'}
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {doc.lines.map((line) => {
                  const prod = products.find((p) => p.id === line.productId);
                  const current = prod?.quantityOnHand ?? 0;
                  const delta = doc.type === 'IMPORT' ? line.quantity : -line.quantity;
                  const after = doc.status === 'COMPLETED' ? current : current + delta;
                  return (
                    <tr key={line.productId}>
                      <td className="px-4 py-3 font-mono text-[13px]">
                        {prod?.code} — {prod?.name}
                      </td>
                      <td className="px-4 py-3 text-right tabular-nums text-on-surface-muted">
                        {formatVnNumber(current)}
                      </td>
                      <td
                        className={`px-4 py-3 text-right tabular-nums font-semibold ${
                          delta >= 0 ? 'text-on-success-container' : 'text-danger'
                        }`}
                      >
                        {delta >= 0 ? `+${formatVnNumber(delta)}` : formatVnNumber(delta)}
                      </td>
                      <td className="px-4 py-3 text-right tabular-nums font-bold text-on-surface">
                        {formatVnNumber(after)}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {/* Confirmation Dialog */}
      {pendingAction && (
        <div
          role="alertdialog"
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-on-surface/40"
        >
          <div className="bg-surface-card border border-border rounded-md p-6 max-w-md w-full shadow-xl">
            <header className="flex items-start gap-3 mb-3">
              <span className="w-10 h-10 rounded-full bg-warning-container text-on-warning-container flex items-center justify-center shrink-0">
                <AlertTriangle className="w-5 h-5" />
              </span>
              <div>
                <h2 className="font-semibold text-[16px] text-on-surface">
                  {pendingAction === 'confirm'
                    ? `Xác nhận hoàn tất chứng từ ${doc.code}?`
                    : pendingAction === 'return'
                    ? 'Trả chứng từ về bản nháp?'
                    : `Hủy chứng từ ${doc.code}?`}
                </h2>
                <p className="text-[13px] text-on-surface-muted mt-1">
                  {pendingAction === 'confirm'
                    ? doc.type === 'IMPORT'
                      ? 'Hệ thống sẽ cộng số lượng nhập vào tồn kho hiện tại và tạo InventoryTransaction.'
                      : 'Hệ thống sẽ trừ số lượng xuất khỏi tồn kho hiện tại và tạo InventoryTransaction.'
                    : pendingAction === 'return'
                    ? 'Chứng từ sẽ chuyển về trạng thái DRAFT để người tạo chỉnh sửa lại.'
                    : 'Chứng từ đã hủy sẽ chuyển sang trạng thái CANCELLED và không thể khôi phục.'}
                </p>
              </div>
            </header>
            <footer className="flex items-center justify-end gap-3 pt-4">
              <button
                type="button"
                onClick={() => setPendingAction(null)}
                className="px-4 py-2 rounded border border-border text-on-surface hover:bg-surface-subtle font-medium text-[14px]"
              >
                Hủy bỏ
              </button>
              <button
                type="button"
                onClick={handleApplyAction}
                className={`px-4 py-2 rounded font-medium text-[14px] ${
                  pendingAction === 'cancel'
                    ? 'bg-danger text-on-danger'
                    : 'bg-primary text-on-primary hover:bg-primary-hover'
                }`}
              >
                Đồng ý thực hiện
              </button>
            </footer>
          </div>
        </div>
      )}
    </div>
  );
}
