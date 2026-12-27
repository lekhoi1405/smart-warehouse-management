import React, { useMemo, useState } from 'react';
import { AlertTriangle, Plus, Search, X } from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { formatVnNumber } from '../data/seedData';
import { Product } from '../types/wms';

const PAGE_SIZE = 8;

export function ProductsScreen() {
  const { products, addProduct, updateProduct, toggleProductStatus, can } = useWms();

  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL');
  const [page, setPage] = useState(1);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingProduct, setEditingProduct] = useState<Product | null>(null);
  const [formCode, setFormCode] = useState('');
  const [formUnit, setFormUnit] = useState('');
  const [formName, setFormName] = useState('');
  const [formCat, setFormCat] = useState('Bao bì');
  const [formMin, setFormMin] = useState(50);
  const [formDesc, setFormDesc] = useState('');
  const [formError, setFormError] = useState('');

  const [deactivateTarget, setDeactivateTarget] = useState<Product | null>(null);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return products.filter((p) => {
      const matchQ = !q || p.code.toLowerCase().includes(q) || p.name.toLowerCase().includes(q);
      const matchCat = category === 'ALL' || p.category === category;
      const matchStatus = statusFilter === 'ALL' || p.status === statusFilter;
      return matchQ && matchCat && matchStatus;
    });
  }, [products, search, category, statusFilter]);

  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const safePage = Math.min(page, totalPages);
  const paginated = filtered.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE);

  const openModal = (prod: Product | null) => {
    setFormError('');
    setEditingProduct(prod);
    if (prod) {
      setFormCode(prod.code);
      setFormUnit(prod.unit);
      setFormName(prod.name);
      setFormCat(prod.category);
      setFormMin(prod.minThreshold);
      setFormDesc(prod.description ?? '');
    } else {
      setFormCode('');
      setFormUnit('');
      setFormName('');
      setFormCat('Bao bì');
      setFormMin(50);
      setFormDesc('');
    }
    setModalOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError('');
    if (!formCode.trim() || !formUnit.trim() || !formName.trim()) {
      setFormError('Vui lòng nhập đầy đủ mã sản phẩm, tên sản phẩm và đơn vị tính.');
      return;
    }
    if (editingProduct) {
      try { await updateProduct(editingProduct.id, {
        code: formCode.trim().toUpperCase(),
        unit: formUnit.trim(),
        name: formName.trim(),
        category: formCat,
        minThreshold: Math.max(0, Number(formMin)),
        description: formDesc.trim(),
      }); } catch (error) { setFormError(error instanceof Error ? error.message : 'Không thể cập nhật sản phẩm.'); return; }
      setModalOpen(false);
    } else {
      const res = await addProduct({
        code: formCode,
        unit: formUnit.trim(),
        name: formName.trim(),
        category: formCat,
        minThreshold: Math.max(0, Number(formMin)),
        status: 'ACTIVE',
        description: formDesc.trim(),
      });
      if (!res.ok) {
        setFormError(res.error ?? 'Không thể thêm sản phẩm.');
        return;
      }
      setModalOpen(false);
    }
  };

  const canManage = can('PRODUCT_MANAGE');

  return (
    <>
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
            Quản lý sản phẩm
          </h1>
          <p className="text-[14px] text-on-surface-muted">
            Danh mục hàng hóa, đơn vị tính và ngưỡng cảnh báo tồn kho tối thiểu.
          </p>
        </div>
        {canManage && (
          <button
            type="button"
            onClick={() => openModal(null)}
            className="whitespace-nowrap inline-flex items-center gap-2 px-4 py-2.5 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px] shrink-0"
          >
            <Plus className="w-[18px] h-[18px]" />
            <span>Thêm sản phẩm</span>
          </button>
        )}
      </div>

      {/* Filters */}
      <section className="bg-surface-card border border-border rounded-md p-4 grid grid-cols-1 md:grid-cols-12 gap-4 items-end">
        <label className="md:col-span-6 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Tìm kiếm</span>
          <div className="relative flex items-center">
            <Search className="w-[18px] h-[18px] text-on-surface-muted absolute left-3 pointer-events-none" />
            <input
              type="search"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(1);
              }}
              placeholder="Tìm theo mã sản phẩm hoặc tên sản phẩm..."
              className="w-full pl-9 pr-3 py-2 rounded border border-border bg-surface-card text-[14px] focus:outline-none focus:border-primary focus:ring-2 focus:ring-primary/20"
            />
          </div>
        </label>

        <label className="md:col-span-3 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Danh mục</span>
          <select
            value={category}
            onChange={(e) => {
              setCategory(e.target.value);
              setPage(1);
            }}
            className="w-full px-3 py-2 rounded border border-border bg-surface-card text-[14px] focus:outline-none focus:border-primary"
          >
            <option value="ALL">Tất cả danh mục</option>
            <option value="Bao bì">Bao bì</option>
            <option value="Vật tư đóng gói">Vật tư đóng gói</option>
            <option value="Thiết bị lưu trữ">Thiết bị lưu trữ</option>
            <option value="Vật tư in ấn">Vật tư in ấn</option>
          </select>
        </label>

        <label className="md:col-span-3 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Trạng thái</span>
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as 'ALL' | 'ACTIVE' | 'INACTIVE');
              setPage(1);
            }}
            className="w-full px-3 py-2 rounded border border-border bg-surface-card text-[14px] focus:outline-none focus:border-primary"
          >
            <option value="ALL">Tất cả trạng thái</option>
            <option value="ACTIVE">Đang sử dụng (ACTIVE)</option>
            <option value="INACTIVE">Ngừng sử dụng (INACTIVE)</option>
          </select>
        </label>
      </section>

      {/* Product Table */}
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
                  Số lượng hiện có
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Ngưỡng tồn tối thiểu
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
              {paginated.length === 0 ? (
                <tr>
                  <td colSpan={8} className="px-4 py-10 text-center text-[14px] text-on-surface-muted">
                    Không có sản phẩm nào phù hợp.
                  </td>
                </tr>
              ) : (
                paginated.map((p) => {
                  const isActive = p.status === 'ACTIVE';
                  return (
                    <tr key={p.id} className="hover:bg-surface">
                      <td
                        className={`px-4 py-3.5 font-mono text-[13px] ${
                          isActive ? 'text-on-surface' : 'text-on-surface-muted'
                        }`}
                      >
                        {p.code}
                      </td>
                      <td
                        className={`px-4 py-3.5 text-[14px] font-medium ${
                          isActive ? 'text-on-surface' : 'text-on-surface-muted'
                        }`}
                      >
                        {p.name}
                      </td>
                      <td className="px-4 py-3.5 text-[14px] text-on-surface-muted">{p.category}</td>
                      <td
                        className={`px-4 py-3.5 text-[14px] ${
                          isActive ? 'text-on-surface' : 'text-on-surface-muted'
                        }`}
                      >
                        {p.unit}
                      </td>
                      <td
                        className={`px-4 py-3.5 text-[14px] text-right tabular-nums font-medium ${
                          isActive ? 'text-on-surface' : 'text-on-surface-muted'
                        }`}
                      >
                        {formatVnNumber(p.quantityOnHand)}
                      </td>
                      <td
                        className={`px-4 py-3.5 text-[14px] text-right tabular-nums ${
                          isActive ? 'text-on-surface' : 'text-on-surface-muted'
                        }`}
                      >
                        {formatVnNumber(p.minThreshold)}
                      </td>
                      <td className="px-4 py-3.5">
                        {isActive ? (
                          <span className="px-2.5 py-1 whitespace-nowrap rounded bg-success-container text-on-success-container font-medium text-[12px]">
                            Đang sử dụng
                          </span>
                        ) : (
                          <span className="px-2.5 py-1 whitespace-nowrap rounded bg-surface-subtle text-on-surface-muted font-medium text-[12px]">
                            Ngừng sử dụng
                          </span>
                        )}
                      </td>
                      <td className="px-4 py-3.5 text-right space-x-1.5 whitespace-nowrap">
                        {canManage ? (
                          <>
                            <button
                              type="button"
                              onClick={() => openModal(p)}
                              className="px-2.5 py-1.5 rounded border border-border hover:bg-surface-subtle text-[12px] font-medium"
                            >
                              Chỉnh sửa
                            </button>
                            {isActive ? (
                              <button
                                type="button"
                                onClick={() => setDeactivateTarget(p)}
                                className="px-2.5 py-1.5 rounded border border-danger/30 text-danger hover:bg-danger-container text-[12px] font-medium"
                              >
                                Ngừng sử dụng
                              </button>
                            ) : (
                              <button
                                type="button"
                                onClick={() => toggleProductStatus(p.id, 'ACTIVE')}
                                className="px-2.5 py-1.5 rounded border border-success/40 text-on-success-container hover:bg-success-container text-[12px] font-medium"
                              >
                                Kích hoạt lại
                              </button>
                            )}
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

        <div className="px-4 py-3 border-t border-border flex flex-wrap items-center justify-between gap-3 bg-surface-card">
          <span className="text-[13px] text-on-surface-muted tabular-nums">
            Hiển thị {filtered.length === 0 ? 0 : (safePage - 1) * PAGE_SIZE + 1}–
            {Math.min(safePage * PAGE_SIZE, filtered.length)} trên {filtered.length} sản phẩm
          </span>
          <div className="flex items-center gap-1">
            <button
              type="button"
              disabled={safePage <= 1}
              onClick={() => setPage((p) => Math.max(1, p - 1))}
              className="px-2.5 py-1 rounded border border-border text-[13px] text-on-surface-muted hover:bg-surface-subtle disabled:opacity-50"
            >
              Trước
            </button>
            {Array.from({ length: totalPages }, (_, idx) => idx + 1).map((n) => (
              <button
                key={n}
                type="button"
                onClick={() => setPage(n)}
                className={`px-2.5 py-1 rounded text-[13px] font-medium ${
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
              className="px-2.5 py-1 rounded border border-border text-[13px] text-on-surface hover:bg-surface-subtle disabled:opacity-50"
            >
              Sau
            </button>
          </div>
        </div>
      </section>

      {/* Add/Edit Product Modal */}
      {modalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-on-surface/40">
          <div className="bg-surface-card border border-border rounded-md p-6 max-w-lg w-full shadow-xl">
            <header className="flex items-center justify-between pb-4 border-b border-border mb-4">
              <h2 className="font-semibold text-[18px] text-on-surface">
                {editingProduct ? 'Chỉnh sửa thông tin sản phẩm' : 'Thêm sản phẩm mới'}
              </h2>
              <button
                type="button"
                onClick={() => setModalOpen(false)}
                className="p-1.5 rounded text-on-surface-muted hover:bg-surface-subtle"
              >
                <X className="w-5 h-5" />
              </button>
            </header>

            <form className="flex flex-col gap-4" onSubmit={handleSave}>
              {formError && (
                <div className="p-3 rounded bg-danger-container text-on-danger-container text-[13px]">
                  {formError}
                </div>
              )}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <label className="flex flex-col gap-1.5">
                  <span className="text-[12px] font-medium text-on-surface">
                    Mã sản phẩm <span className="text-danger">*</span>
                  </span>
                  <input
                    type="text"
                    required
                    value={formCode}
                    onChange={(e) => setFormCode(e.target.value)}
                    placeholder="VD: SP-013"
                    className="px-3 py-2 rounded border border-border text-[14px] font-mono focus:outline-none focus:border-primary"
                  />
                </label>
                <label className="flex flex-col gap-1.5">
                  <span className="text-[12px] font-medium text-on-surface">
                    Đơn vị tính <span className="text-danger">*</span>
                  </span>
                  <input
                    type="text"
                    required
                    value={formUnit}
                    onChange={(e) => setFormUnit(e.target.value)}
                    placeholder="VD: Cái, Cuộn, Hộp"
                    className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
                  />
                </label>
              </div>

              <label className="flex flex-col gap-1.5">
                <span className="text-[12px] font-medium text-on-surface">
                  Tên sản phẩm <span className="text-danger">*</span>
                </span>
                <input
                  type="text"
                  required
                  value={formName}
                  onChange={(e) => setFormName(e.target.value)}
                  placeholder="Nhập tên sản phẩm"
                  className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
                />
              </label>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <label className="flex flex-col gap-1.5">
                  <span className="text-[12px] font-medium text-on-surface">Danh mục</span>
                  <select
                    value={formCat}
                    onChange={(e) => setFormCat(e.target.value)}
                    className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
                  >
                    <option value="Bao bì">Bao bì</option>
                    <option value="Vật tư đóng gói">Vật tư đóng gói</option>
                    <option value="Thiết bị lưu trữ">Thiết bị lưu trữ</option>
                    <option value="Vật tư in ấn">Vật tư in ấn</option>
                  </select>
                </label>
                <label className="flex flex-col gap-1.5">
                  <span className="text-[12px] font-medium text-on-surface">
                    Ngưỡng tồn tối thiểu <span className="text-danger">*</span>
                  </span>
                  <input
                    type="number"
                    min={0}
                    required
                    value={formMin}
                    onChange={(e) => setFormMin(Number(e.target.value))}
                    className="px-3 py-2 rounded border border-border text-[14px] tabular-nums focus:outline-none focus:border-primary"
                  />
                </label>
              </div>

              <label className="flex flex-col gap-1.5">
                <span className="text-[12px] font-medium text-on-surface">Mô tả</span>
                <textarea
                  rows={2}
                  value={formDesc}
                  onChange={(e) => setFormDesc(e.target.value)}
                  placeholder="Thông tin quy cách đóng gói, kích thước..."
                  className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
                />
              </label>

              <footer className="flex items-center justify-end gap-3 pt-3 border-t border-border">
                <button
                  type="button"
                  onClick={() => setModalOpen(false)}
                  className="px-4 py-2 rounded border border-border text-on-surface hover:bg-surface-subtle font-medium text-[14px]"
                >
                  Hủy bỏ
                </button>
                <button
                  type="submit"
                  className="px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
                >
                  Lưu sản phẩm
                </button>
              </footer>
            </form>
          </div>
        </div>
      )}

      {/* Deactivate Confirmation Dialog */}
      {deactivateTarget && (
        <div
          role="alertdialog"
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-on-surface/40"
        >
          <div className="bg-surface-card border border-border rounded-md p-6 max-w-md w-full shadow-xl">
            <header className="flex items-start gap-3 mb-3">
              <span className="w-10 h-10 rounded-full bg-danger-container text-danger flex items-center justify-center shrink-0">
                <AlertTriangle className="w-5 h-5" />
              </span>
              <div>
                <h2 className="font-semibold text-[16px] text-on-surface">
                  Ngừng sử dụng sản phẩm {deactivateTarget.code}?
                </h2>
                <p className="text-[13px] text-on-surface-muted mt-1">
                  Sản phẩm sẽ chuyển sang trạng thái Ngừng sử dụng (INACTIVE) và không thể chọn trong
                  chứng từ mới. Lịch sử tồn kho vẫn được giữ nguyên.
                </p>
              </div>
            </header>
            <footer className="flex items-center justify-end gap-3 pt-4">
              <button
                type="button"
                onClick={() => setDeactivateTarget(null)}
                className="px-4 py-2 rounded border border-border text-on-surface hover:bg-surface-subtle font-medium text-[14px]"
              >
                Hủy bỏ
              </button>
              <button
                type="button"
                onClick={() => {
                  toggleProductStatus(deactivateTarget.id, 'INACTIVE');
                  setDeactivateTarget(null);
                }}
                className="px-4 py-2 rounded bg-danger text-on-danger hover:opacity-90 font-medium text-[14px]"
              >
                Xác nhận ngừng sử dụng
              </button>
            </footer>
          </div>
        </div>
      )}
    </>
  );
}
