import React, { useMemo, useState } from 'react';
import { FilePlus2, Search, Send } from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { StockDocumentStatus, StockDocumentType } from '../types/wms';

export function StockDocumentsScreen() {
  const { stockDocuments, suppliers, navigate, can } = useWms();

  const [searchCode, setSearchCode] = useState('');
  const [docType, setDocType] = useState<'ALL' | StockDocumentType>('ALL');
  const [statusFilter, setStatusFilter] = useState<'ALL' | StockDocumentStatus>('ALL');
  const [dateRange, setDateRange] = useState('');

  const filtered = useMemo(() => {
    const q = searchCode.trim().toLowerCase();
    const dQ = dateRange.trim().toLowerCase();
    return stockDocuments.filter((d) => {
      const matchCode = !q || d.code.toLowerCase().includes(q);
      const matchType = docType === 'ALL' || d.type === docType;
      const matchStatus = statusFilter === 'ALL' || d.status === statusFilter;
      const matchDate = !dQ || d.date.toLowerCase().includes(dQ);
      return matchCode && matchType && matchStatus && matchDate;
    });
  }, [stockDocuments, searchCode, docType, statusFilter, dateRange]);

  const statusMeta: Record<StockDocumentStatus, { label: string; cls: string }> = {
    DRAFT: { label: 'Bản nháp', cls: 'bg-surface-subtle text-on-surface-muted' },
    PENDING_CHECK: { label: 'Chờ xác nhận', cls: 'bg-warning-container text-on-warning-container' },
    RECORDED: { label: 'Đã ghi nhận', cls: 'bg-info-container text-on-info-container' },
    COMPLETED: { label: 'Hoàn tất', cls: 'bg-success-container text-on-success-container' },
    CANCELLED: { label: 'Đã hủy', cls: 'bg-danger-container text-on-danger-container' },
  };

  return (
    <>
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
            Quản lý phiếu nhập / xuất kho
          </h1>
          <p className="text-[14px] text-on-surface-muted">
            Theo dõi và xử lý các chứng từ nhập kho từ nhà cung cấp và xuất kho nội bộ.
          </p>
        </div>
        {can('STOCK_DOCUMENT_WRITE') && (
          <div className="flex items-center gap-3 shrink-0">
            <button
              type="button"
              onClick={() => navigate('stock-document-form', { docType: 'IMPORT' })}
              className="whitespace-nowrap inline-flex items-center gap-2 px-4 py-2.5 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
            >
              <FilePlus2 className="w-[18px] h-[18px]" />
              <span>Tạo phiếu nhập</span>
            </button>
            <button
              type="button"
              onClick={() => navigate('stock-document-form', { docType: 'EXPORT' })}
              className="whitespace-nowrap inline-flex items-center gap-2 px-4 py-2.5 rounded bg-surface-card border border-border text-on-surface hover:bg-surface-subtle font-medium text-[14px]"
            >
              <Send className="w-[18px] h-[18px]" />
              <span>Tạo phiếu xuất</span>
            </button>
          </div>
        )}
      </div>

      {/* Filters */}
      <section className="bg-surface-card border border-border rounded-md p-4 grid grid-cols-1 md:grid-cols-12 gap-4 items-end">
        <label className="md:col-span-4 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Tìm kiếm mã chứng từ</span>
          <div className="relative flex items-center">
            <Search className="w-[18px] h-[18px] text-on-surface-muted absolute left-3 pointer-events-none" />
            <input
              type="search"
              value={searchCode}
              onChange={(e) => setSearchCode(e.target.value)}
              placeholder="VD: PN-2026-0142..."
              className="w-full pl-9 pr-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
            />
          </div>
        </label>

        <label className="md:col-span-2 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Loại chứng từ</span>
          <select
            value={docType}
            onChange={(e) => setDocType(e.target.value as 'ALL' | StockDocumentType)}
            className="w-full px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
          >
            <option value="ALL">Tất cả (IMPORT / EXPORT)</option>
            <option value="IMPORT">Phiếu nhập (IMPORT)</option>
            <option value="EXPORT">Phiếu xuất (EXPORT)</option>
          </select>
        </label>

        <label className="md:col-span-3 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Trạng thái chứng từ</span>
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value as 'ALL' | StockDocumentStatus)}
            className="w-full px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
          >
            <option value="ALL">Tất cả trạng thái</option>
            <option value="DRAFT">Bản nháp (DRAFT)</option>
            <option value="PENDING_CHECK">Chờ xác nhận (PENDING_CHECK)</option>
            <option value="RECORDED">Đã ghi nhận (RECORDED)</option>
            <option value="COMPLETED">Hoàn tất (COMPLETED)</option>
            <option value="CANCELLED">Đã hủy (CANCELLED)</option>
          </select>
        </label>

        <label className="md:col-span-3 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Lọc theo ngày</span>
          <input
            type="text"
            value={dateRange}
            onChange={(e) => setDateRange(e.target.value)}
            placeholder="VD: 03/12/2026 hoặc 12/2026"
            className="w-full px-3 py-2 rounded border border-border text-[14px] tabular-nums focus:outline-none focus:border-primary"
          />
        </label>
      </section>

      {/* Documents Table */}
      <section className="bg-surface-card border border-border rounded-md overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead className="bg-surface-subtle border-b border-border">
              <tr>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Mã chứng từ
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Loại chứng từ
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Nhà cung cấp
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Ngày chứng từ
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Người tạo
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Trạng thái
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Thao tác
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {filtered.length === 0 ? (
                <tr>
                  <td colSpan={7} className="px-4 py-10 text-center text-[14px] text-on-surface-muted">
                    Không tìm thấy chứng từ nào phù hợp.
                  </td>
                </tr>
              ) : (
                filtered.map((doc) => {
                  const sup = doc.supplierId
                    ? suppliers.find((s) => s.id === doc.supplierId)?.name ?? '—'
                    : '—';
                  const st = statusMeta[doc.status];
                  const isCancelled = doc.status === 'CANCELLED';
                  return (
                    <tr key={doc.id} className="hover:bg-surface">
                      <td className="px-4 py-3.5 font-mono text-[13px]">
                        <button
                          type="button"
                          onClick={() => navigate('stock-document-detail', { docId: doc.id })}
                          className={`hover:underline font-medium ${
                            isCancelled ? 'text-on-surface-muted' : 'text-primary'
                          }`}
                        >
                          {doc.code}
                        </button>
                      </td>
                      <td className="px-4 py-3.5">
                        <span
                          className={`px-2 py-0.5 rounded font-semibold text-[11px] ${
                            doc.type === 'IMPORT'
                              ? 'bg-primary-container text-on-primary-container'
                              : 'bg-info-container text-on-info-container'
                          }`}
                        >
                          {doc.type}
                        </span>
                      </td>
                      <td
                        className={`px-4 py-3.5 text-[14px] ${
                          doc.type === 'IMPORT' && !isCancelled ? 'text-on-surface' : 'text-on-surface-muted'
                        }`}
                      >
                        {sup}
                      </td>
                      <td
                        className={`px-4 py-3.5 text-[14px] tabular-nums ${
                          isCancelled ? 'text-on-surface-muted' : 'text-on-surface'
                        }`}
                      >
                        {doc.date}
                      </td>
                      <td
                        className={`px-4 py-3.5 text-[14px] ${
                          isCancelled ? 'text-on-surface-muted' : 'text-on-surface'
                        }`}
                      >
                        {doc.createdBy}
                      </td>
                      <td className="px-4 py-3.5">
                        <span
                          className={`px-2.5 py-1 whitespace-nowrap rounded font-medium text-[12px] ${st.cls}`}
                        >
                          {st.label}
                        </span>
                      </td>
                      <td className="px-4 py-3.5 text-right space-x-1.5 whitespace-nowrap">
                        {doc.status === 'DRAFT' && can('STOCK_DOCUMENT_WRITE') && (
                          <button
                            type="button"
                            onClick={() =>
                              navigate('stock-document-form', { docId: doc.id, docType: doc.type })
                            }
                            className="px-3 py-1.5 rounded border border-border hover:bg-surface-subtle font-medium text-[12px]"
                          >
                            Sửa nháp
                          </button>
                        )}
                        <button
                          type="button"
                          onClick={() => navigate('stock-document-detail', { docId: doc.id })}
                          className="px-3 py-1.5 rounded border border-border hover:bg-surface-subtle font-medium text-[12px]"
                        >
                          {doc.status === 'DRAFT' ? 'Chi tiết' : 'Xem chi tiết'}
                        </button>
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
