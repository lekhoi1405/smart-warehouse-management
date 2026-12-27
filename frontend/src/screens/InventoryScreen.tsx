import React, { useMemo, useState } from 'react';
import {
  ClipboardCheck,
  Eye,
  FilePlus2,
  Info,
  Search,
  X,
} from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { formatVnNumber, getStockLevel } from '../data/seedData';
import { Product } from '../types/wms';

const PAGE_SIZE = 6;

export function InventoryScreen() {
  const { products, screenParams, navigate, can, transactions } = useWms();

  const [search, setSearch] = useState(screenParams.searchQuery ?? '');
  const [category, setCategory] = useState('ALL');
  const [productStatus, setProductStatus] = useState<'ACTIVE' | 'INACTIVE' | 'ALL'>('ACTIVE');
  const [stockLevel, setStockLevel] = useState<'ALL' | 'NORMAL' | 'LOW' | 'OUT_OF_STOCK'>('ALL');
  const [page, setPage] = useState(1);
  const [selectedProduct, setSelectedProduct] = useState<Product | null>(null);

  const categories = useMemo(
    () => Array.from(new Set(products.map((p) => p.category))),
    [products]
  );

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return products.filter((p) => {
      const matchQ =
        !q || p.code.toLowerCase().includes(q) || p.name.toLowerCase().includes(q);
      const matchCat = category === 'ALL' || p.category === category;
      const matchStatus = productStatus === 'ALL' || p.status === productStatus;
      const lvl = getStockLevel(p);
      const matchLvl = stockLevel === 'ALL' || lvl === stockLevel;
      return matchQ && matchCat && matchStatus && matchLvl;
    });
  }, [products, search, category, productStatus, stockLevel]);

  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const safePage = Math.min(page, totalPages);
  const paginated = filtered.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE);

  const productTxs = useMemo(() => {
    if (!selectedProduct) return [];
    return transactions.filter((t) => t.productId === selectedProduct.id).slice(0, 5);
  }, [selectedProduct, transactions]);

  return (
    <>
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
            Quản lý tồn kho
          </h1>
          <p className="text-[14px] text-on-surface-muted">
            Theo dõi số lượng tồn kho hiện tại. Số lượng chỉ được thay đổi qua chứng từ nhập/xuất hoặc
            kiểm kê đã xác nhận.
          </p>
        </div>
        <div className="flex items-center gap-3 shrink-0">
          {can('STOCK_DOCUMENT_WRITE') && (
            <button
              type="button"
              onClick={() => navigate('stock-document-form', { docType: 'IMPORT' })}
              className="whitespace-nowrap inline-flex items-center gap-2 px-3.5 py-2 rounded bg-surface-card border border-border text-on-surface hover:bg-surface-subtle font-medium text-[14px]"
            >
              <FilePlus2 className="w-[18px] h-[18px]" />
              <span>Lập phiếu nhập</span>
            </button>
          )}
          {can('STOCKTAKE_WRITE') && (
            <button
              type="button"
              onClick={() => navigate('stocktake-form')}
              className="whitespace-nowrap inline-flex items-center gap-2 px-3.5 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
            >
              <ClipboardCheck className="w-[18px] h-[18px]" />
              <span>Tạo phiếu kiểm kê</span>
            </button>
          )}
        </div>
      </div>

      {/* Filters */}
      <section className="bg-surface-card border border-border rounded-md p-4 grid grid-cols-1 md:grid-cols-12 gap-4 items-end">
        <label className="md:col-span-5 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Tìm kiếm sản phẩm</span>
          <div className="relative flex items-center">
            <Search className="w-[18px] h-[18px] text-on-surface-muted absolute left-3 pointer-events-none" />
            <input
              type="search"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(1);
              }}
              placeholder="Nhập mã sản phẩm hoặc tên sản phẩm..."
              className="w-full pl-9 pr-3 py-2 rounded border border-border bg-surface-card text-[14px] focus:outline-none focus:border-primary focus:ring-2 focus:ring-primary/20"
            />
          </div>
        </label>

        <label className="md:col-span-2 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Danh mục</span>
          <select
            value={category}
            onChange={(e) => {
              setCategory(e.target.value);
              setPage(1);
            }}
            className="w-full px-3 py-2 rounded border border-border bg-surface-card text-[14px] focus:outline-none focus:border-primary focus:ring-2 focus:ring-primary/20"
          >
            <option value="ALL">Tất cả danh mục</option>
            {categories.map((c) => (
              <option key={c} value={c}>
                {c}
              </option>
            ))}
          </select>
        </label>

        <label className="md:col-span-2 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Trạng thái sản phẩm</span>
          <select
            value={productStatus}
            onChange={(e) => {
              setProductStatus(e.target.value as 'ACTIVE' | 'INACTIVE' | 'ALL');
              setPage(1);
            }}
            className="w-full px-3 py-2 rounded border border-border bg-surface-card text-[14px] focus:outline-none focus:border-primary focus:ring-2 focus:ring-primary/20"
          >
            <option value="ACTIVE">Đang sử dụng</option>
            <option value="INACTIVE">Ngừng sử dụng</option>
            <option value="ALL">Tất cả</option>
          </select>
        </label>

        <label className="md:col-span-3 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Mức tồn kho</span>
          <select
            value={stockLevel}
            onChange={(e) => {
              setStockLevel(e.target.value as 'ALL' | 'NORMAL' | 'LOW' | 'OUT_OF_STOCK');
              setPage(1);
            }}
            className="w-full px-3 py-2 rounded border border-border bg-surface-card text-[14px] focus:outline-none focus:border-primary focus:ring-2 focus:ring-primary/20"
          >
            <option value="ALL">Tất cả mức tồn</option>
            <option value="NORMAL">Bình thường (NORMAL)</option>
            <option value="LOW">Tồn kho thấp (LOW)</option>
            <option value="OUT_OF_STOCK">Hết hàng (OUT_OF_STOCK)</option>
          </select>
        </label>
      </section>

      {/* Inventory Table */}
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
                  Danh mục
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Đơn vị tính
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Số lượng tồn
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Ngưỡng tối thiểu
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Mức tồn kho
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Cập nhật lần cuối
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Thao tác
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {paginated.length === 0 ? (
                <tr>
                  <td colSpan={9} className="px-4 py-10 text-center text-[14px] text-on-surface-muted">
                    Không tìm thấy sản phẩm phù hợp với bộ lọc hiện tại.
                  </td>
                </tr>
              ) : (
                paginated.map((p) => {
                  const lvl = getStockLevel(p);
                  const qtyCls =
                    lvl === 'OUT_OF_STOCK'
                      ? 'text-danger'
                      : lvl === 'LOW'
                      ? 'text-on-warning-container'
                      : 'text-on-surface';
                  const badge =
                    lvl === 'NORMAL'
                      ? { cls: 'bg-success-container text-on-success-container', label: 'Bình thường' }
                      : lvl === 'LOW'
                      ? { cls: 'bg-warning-container text-on-warning-container', label: 'Tồn kho thấp' }
                      : { cls: 'bg-danger-container text-on-danger-container', label: 'Hết hàng' };
                  return (
                    <tr key={p.id} className="hover:bg-surface">
                      <td className="px-4 py-3.5 font-mono text-[13px] text-on-surface">{p.code}</td>
                      <td className="px-4 py-3.5 text-[14px] text-on-surface font-medium">{p.name}</td>
                      <td className="px-4 py-3.5 text-[14px] text-on-surface-muted">{p.category}</td>
                      <td className="px-4 py-3.5 text-[14px] text-on-surface">{p.unit}</td>
                      <td className={`px-4 py-3.5 text-[14px] text-right font-semibold tabular-nums ${qtyCls}`}>
                        {formatVnNumber(p.quantityOnHand)}
                      </td>
                      <td className="px-4 py-3.5 text-[14px] text-on-surface-muted text-right tabular-nums">
                        {formatVnNumber(p.minThreshold)}
                      </td>
                      <td className="px-4 py-3.5">
                        <span
                          className={`inline-flex items-center px-2.5 py-1 whitespace-nowrap rounded text-[12px] font-medium ${badge.cls}`}
                        >
                          {badge.label}
                        </span>
                      </td>
                      <td className="px-4 py-3.5 text-[13px] text-on-surface-muted tabular-nums">
                        {p.updatedAt}
                      </td>
                      <td className="px-4 py-3.5 text-right">
                        <button
                          type="button"
                          onClick={() => setSelectedProduct(p)}
                          className="whitespace-nowrap inline-flex items-center gap-1 px-2.5 py-1.5 rounded border border-border bg-surface-card hover:bg-surface-subtle text-[12px] font-medium text-on-surface"
                        >
                          <Eye className="w-4 h-4" />
                          <span>Chi tiết</span>
                        </button>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>

        <div className="px-4 py-3 border-t border-border flex flex-wrap items-center justify-between gap-3 bg-surface-card">
          <span className="text-[13px] text-on-surface-muted tabular-nums">
            Hiển thị {filtered.length === 0 ? 0 : (safePage - 1) * PAGE_SIZE + 1}–
            {Math.min(safePage * PAGE_SIZE, filtered.length)} trên {filtered.length} sản phẩm tồn kho
          </span>
          <div className="flex items-center gap-1">
            <button
              type="button"
              disabled={safePage <= 1}
              onClick={() => setPage((p) => Math.max(1, p - 1))}
              className="whitespace-nowrap px-2.5 py-1 rounded border border-border text-[13px] text-on-surface-muted hover:bg-surface-subtle disabled:opacity-50"
            >
              Trước
            </button>
            {Array.from({ length: totalPages }, (_, idx) => idx + 1).map((n) => (
              <button
                key={n}
                type="button"
                onClick={() => setPage(n)}
                className={`whitespace-nowrap px-2.5 py-1 rounded text-[13px] font-medium ${
                  n === safePage
                    ? 'bg-primary text-on-primary'
                    : 'border border-border text-on-surface hover:bg-surface-subtle'
                }`}
              >
                {n}
              </button>
            ))}
            <button
              type="button"
              disabled={safePage >= totalPages}
              onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
              className="whitespace-nowrap px-2.5 py-1 rounded border border-border text-[13px] text-on-surface hover:bg-surface-subtle disabled:opacity-50"
            >
              Sau
            </button>
          </div>
        </div>
      </section>

      {/* Inventory Detail Slide-over Drawer */}
      {selectedProduct && (
        <div className="fixed inset-0 z-40 flex justify-end bg-on-surface/40">
          <div
            className="fixed inset-0"
            onClick={() => setSelectedProduct(null)}
            aria-hidden="true"
          />
          <div className="relative z-10 w-full max-w-md bg-surface-card h-full border-l border-border p-6 flex flex-col justify-between overflow-y-auto shadow-xl">
            <div className="flex flex-col gap-5">
              <header className="flex items-center justify-between pb-4 border-b border-border">
                <div>
                  <span className="text-[11px] font-semibold text-on-surface-muted uppercase">
                    Chi tiết tồn kho
                  </span>
                  <h2 className="font-mono text-[18px] font-semibold text-primary">
                    {selectedProduct.code}
                  </h2>
                </div>
                <button
                  type="button"
                  onClick={() => setSelectedProduct(null)}
                  aria-label="Đóng chi tiết"
                  className="p-2 rounded text-on-surface-muted hover:bg-surface-subtle"
                >
                  <X className="w-5 h-5" />
                </button>
              </header>

              <div className="flex flex-col gap-3">
                <div>
                  <span className="text-[11px] font-medium text-on-surface-muted">Tên sản phẩm</span>
                  <p className="font-semibold text-[16px] text-on-surface">{selectedProduct.name}</p>
                </div>

                <div className="grid grid-cols-2 gap-4 pt-2">
                  <div className="p-3 rounded bg-surface border border-border">
                    <span className="text-[11px] font-medium text-on-surface-muted">
                      Số lượng hiện tại
                    </span>
                    <p className="font-bold text-[24px] text-on-surface tabular-nums mt-1">
                      {formatVnNumber(selectedProduct.quantityOnHand)} {selectedProduct.unit}
                    </p>
                  </div>
                  <div className="p-3 rounded bg-surface border border-border">
                    <span className="text-[11px] font-medium text-on-surface-muted">
                      Ngưỡng tồn tối thiểu
                    </span>
                    <p className="font-bold text-[24px] text-on-surface-muted tabular-nums mt-1">
                      {formatVnNumber(selectedProduct.minThreshold)} {selectedProduct.unit}
                    </p>
                  </div>
                </div>

                <div className="grid grid-cols-2 gap-4 text-[13px] pt-2">
                  <div>
                    <span className="text-on-surface-muted block">Danh mục</span>
                    <strong className="text-on-surface">{selectedProduct.category}</strong>
                  </div>
                  <div>
                    <span className="text-on-surface-muted block">Đơn vị tính</span>
                    <strong className="text-on-surface">{selectedProduct.unit}</strong>
                  </div>
                  <div>
                    <span className="text-on-surface-muted block">Trạng thái tồn</span>
                    <strong className="text-on-surface">
                      {getStockLevel(selectedProduct) === 'NORMAL'
                        ? 'Bình thường'
                        : getStockLevel(selectedProduct) === 'LOW'
                        ? 'Tồn kho thấp'
                        : 'Hết hàng'}
                    </strong>
                  </div>
                  <div>
                    <span className="text-on-surface-muted block">Cập nhật lần cuối</span>
                    <strong className="text-on-surface tabular-nums">{selectedProduct.updatedAt}</strong>
                  </div>
                </div>
              </div>

              <div className="p-3.5 rounded bg-info-container/60 border border-info/30 text-on-info-container flex items-start gap-2.5">
                <Info className="w-[18px] h-[18px] shrink-0 mt-0.5" />
                <p className="text-[13px]">
                  Số lượng tồn kho (quantity_on_hand) không thể chỉnh sửa trực tiếp tại đây. Mọi thay
                  đổi phải được thực hiện thông qua phiếu nhập/xuất hoặc phiếu kiểm kê đã xác nhận.
                </p>
              </div>

              {productTxs.length > 0 && (
                <div className="flex flex-col gap-2">
                  <span className="text-[12px] font-semibold text-on-surface-muted uppercase">
                    Giao dịch kho gần đây
                  </span>
                  <div className="border border-border rounded divide-y divide-border">
                    {productTxs.map((tx) => (
                      <div key={tx.id} className="px-3 py-2 flex items-center justify-between text-[13px]">
                        <div>
                          <span className="font-mono font-medium text-on-surface">
                            {tx.referenceCode}
                          </span>
                          <span className="block text-[11px] text-on-surface-muted tabular-nums">
                            {tx.createdAt}
                          </span>
                        </div>
                        <span
                          className={`font-semibold tabular-nums ${
                            tx.delta >= 0 ? 'text-on-success-container' : 'text-danger'
                          }`}
                        >
                          {tx.delta >= 0 ? `+${formatVnNumber(tx.delta)}` : formatVnNumber(tx.delta)}
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>

            <footer className="pt-4 mt-6 border-t border-border flex items-center justify-between gap-3">
              <button
                type="button"
                onClick={() => {
                  setSelectedProduct(null);
                  navigate('products');
                }}
                className="px-4 py-2 rounded border border-border bg-surface-card hover:bg-surface-subtle font-medium text-[14px] text-on-surface"
              >
                Xem sản phẩm
              </button>
              {can('STOCK_DOCUMENT_WRITE') && (
                <button
                  type="button"
                  onClick={() => {
                    setSelectedProduct(null);
                    navigate('stock-document-form', { docType: 'IMPORT' });
                  }}
                  className="px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
                >
                  Lập phiếu nhập
                </button>
              )}
            </footer>
          </div>
        </div>
      )}
    </>
  );
}
