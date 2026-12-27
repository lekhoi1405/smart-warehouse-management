import React, { useMemo, useState } from 'react';
import { AlertTriangle, ArrowLeft, Plus, Trash2 } from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { formatVnNumber } from '../data/seedData';
import { StocktakeLine } from '../types/wms';

export function StocktakeFormScreen() {
  const {
    products,
    stocktakes,
    screenParams,
    navigate,
    saveStocktake,
    confirmStocktake,
    cancelStocktake,
    can,
  } = useWms();

  const existing = useMemo(
    () => (screenParams.stocktakeId ? stocktakes.find((s) => s.id === screenParams.stocktakeId) : undefined),
    [screenParams.stocktakeId, stocktakes]
  );

  const isReadOnly = existing ? existing.status !== 'DRAFT' : false;
  const activeProducts = useMemo(() => products.filter((p) => p.status === 'ACTIVE'), [products]);

  const [code, setCode] = useState(
    existing?.code ?? `KK-2026-00${25 + stocktakes.length}`
  );
  const [dateStr, setDateStr] = useState(existing?.date ?? '03/12/2026');
  const [note, setNote] = useState(existing?.note ?? 'Kiểm kê định kỳ đầu tháng 12/2026');
  const [items, setItems] = useState<StocktakeLine[]>(
    existing?.items ??
      activeProducts.slice(0, 4).map((p) => ({
        productId: p.id,
        systemQty: p.quantityOnHand,
        actualQty: p.quantityOnHand,
        note: '',
      }))
  );

  const [confirmOpen, setConfirmOpen] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const summary = useMemo(() => {
    let match = 0;
    let surplus = 0;
    let shortage = 0;
    items.forEach((it) => {
      const prod = products.find((p) => p.id === it.productId);
      const sys = isReadOnly ? it.systemQty : prod?.quantityOnHand ?? it.systemQty;
      if (it.actualQty > sys) surplus++;
      else if (it.actualQty < sys) shortage++;
      else match++;
    });
    return { total: items.length, match, surplus, shortage };
  }, [items, products, isReadOnly]);

  const updateItem = (idx: number, patch: Partial<StocktakeLine>) => {
    setItems((prev) => prev.map((it, i) => (i === idx ? { ...it, ...patch } : it)));
  };

  const addProductRow = () => {
    const unused = activeProducts.find((p) => !items.some((i) => i.productId === p.id));
    if (!unused) return;
    setItems((prev) => [
      ...prev,
      { productId: unused.id, systemQty: unused.quantityOnHand, actualQty: unused.quantityOnHand, note: '' },
    ]);
  };

  const removeRow = (idx: number) => {
    setItems((prev) => prev.filter((_, i) => i !== idx));
  };

  const validateForm = (): string | null => {
    if (!code.trim()) return 'Vui lòng nhập mã phiếu kiểm kê.';
    if (stocktakes.some((slip) => slip.id !== existing?.id && slip.code.toLowerCase() === code.trim().toLowerCase())) {
      return 'Mã phiếu kiểm kê đã tồn tại.';
    }
    const dateMatch = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(dateStr.trim());
    if (!dateMatch) return 'Ngày kiểm kê phải có định dạng DD/MM/YYYY.';
    const [, day, month, year] = dateMatch;
    const parsedDate = new Date(Number(year), Number(month) - 1, Number(day));
    if (parsedDate.getFullYear() !== Number(year) || parsedDate.getMonth() !== Number(month) - 1 || parsedDate.getDate() !== Number(day)) {
      return 'Ngày kiểm kê không hợp lệ.';
    }
    if (items.length === 0) return 'Phiếu kiểm kê cần có ít nhất một sản phẩm.';
    const ids = items.map((item) => item.productId);
    if (new Set(ids).size !== ids.length) return 'Không được chọn trùng sản phẩm trong phiếu kiểm kê.';
    if (items.some((item) => !Number.isInteger(item.actualQty) || item.actualQty < 0)) {
      return 'Số lượng thực tế phải là số nguyên không âm.';
    }
    return null;
  };

  const handleSaveDraft = async () => {
    const error = validateForm();
    if (error) {
      setErrorMsg(error);
      return;
    }
    try { await saveStocktake({
      id: existing?.id,
      code,
      date: dateStr,
      isoDate: `${dateStr.slice(6, 10)}-${dateStr.slice(3, 5)}-${dateStr.slice(0, 2)}`,
      note,
      items: items.map((it) => {
        const prod = products.find((p) => p.id === it.productId);
        return { ...it, systemQty: prod?.quantityOnHand ?? it.systemQty };
      }),
    });
    navigate('stocktaking');
    } catch (error) { setErrorMsg(error instanceof Error ? error.message : 'Không thể lưu phiếu kiểm kê.'); }
  };

  const handleConfirmAdjustment = async () => {
    const validationError = validateForm();
    if (validationError) {
      setErrorMsg(validationError);
      setConfirmOpen(false);
      return;
    }
    const result = await confirmStocktake({
      id: existing?.id,
      code,
      date: dateStr,
      isoDate: `${dateStr.slice(6, 10)}-${dateStr.slice(3, 5)}-${dateStr.slice(0, 2)}`,
      note,
      items: items.map((it) => {
        const prod = products.find((p) => p.id === it.productId);
        return { ...it, systemQty: prod?.quantityOnHand ?? it.systemQty };
      }),
    });
    if (!result.ok) {
      setErrorMsg(result.error ?? 'Không thể xác nhận phiếu kiểm kê.');
      setConfirmOpen(false);
      return;
    }
    setConfirmOpen(false);
    navigate('inventory');
  };

  return (
    <div className="flex flex-col gap-6 max-w-6xl">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-start gap-3">
          <button
            type="button"
            onClick={() => navigate('stocktaking')}
            aria-label="Quay lại danh sách kiểm kê"
            className="mt-0.5 p-2 rounded border border-border bg-surface-card text-on-surface-muted hover:bg-surface-subtle"
          >
            <ArrowLeft className="w-4 h-4" />
          </button>
          <div>
            <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
              {isReadOnly ? `Chi tiết phiếu kiểm kê ${code}` : 'Lập phiếu kiểm kê kho'}
            </h1>
            <p className="text-[14px] text-on-surface-muted">
              Nhập số lượng thực tế kiểm đếm. Hệ thống tự động tính chênh lệch (Thực tế − Hệ thống).
            </p>
          </div>
        </div>
      </div>

      {errorMsg && (
        <div role="alert" className="rounded border border-danger/30 bg-danger-container p-3 text-[13px] text-on-danger-container">
          {errorMsg}
        </div>
      )}

      {/* Header Fields */}
      <section className="bg-surface-card border border-border rounded-md p-5 grid grid-cols-1 md:grid-cols-3 gap-5">
        <label className="flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">
            Mã phiếu kiểm kê <span className="text-danger">*</span>
          </span>
          <input
            type="text"
            disabled={isReadOnly}
            value={code}
            onChange={(e) => setCode(e.target.value)}
            className="px-3 py-2 rounded border border-border font-mono text-[14px] focus:outline-none focus:border-primary disabled:bg-surface-subtle"
          />
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">
            Ngày kiểm kê <span className="text-danger">*</span>
          </span>
          <input
            type="text"
            disabled={isReadOnly}
            value={dateStr}
            onChange={(e) => setDateStr(e.target.value)}
            className="px-3 py-2 rounded border border-border text-[14px] tabular-nums focus:outline-none focus:border-primary disabled:bg-surface-subtle"
          />
        </label>
        <label className="flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Ghi chú</span>
          <input
            type="text"
            disabled={isReadOnly}
            value={note}
            onChange={(e) => setNote(e.target.value)}
            className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary disabled:bg-surface-subtle"
          />
        </label>
      </section>

      {/* Review Summary Strip */}
      <section className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-surface-card border border-border rounded-md p-4">
          <span className="text-[12px] font-medium text-on-surface-muted">Tổng SP kiểm kê</span>
          <p className="font-bold text-[24px] text-on-surface tabular-nums mt-1">{summary.total}</p>
        </div>
        <div className="bg-surface-card border border-border rounded-md p-4">
          <span className="text-[12px] font-medium text-on-surface-muted">Khớp số liệu</span>
          <p className="font-bold text-[24px] text-on-success-container tabular-nums mt-1">
            {summary.match}
          </p>
        </div>
        <div className="bg-surface-card border border-border rounded-md p-4">
          <span className="text-[12px] font-medium text-on-surface-muted">Thừa hàng</span>
          <p className="font-bold text-[24px] text-on-info-container tabular-nums mt-1">
            {summary.surplus}
          </p>
        </div>
        <div className="bg-surface-card border border-border rounded-md p-4">
          <span className="text-[12px] font-medium text-on-surface-muted">Thiếu hàng</span>
          <p className="font-bold text-[24px] text-danger tabular-nums mt-1">{summary.shortage}</p>
        </div>
      </section>

      {/* Stocktake Detail Table */}
      <section className="bg-surface-card border border-border rounded-md overflow-hidden">
        {!isReadOnly && (
          <div className="px-5 py-3.5 border-b border-border flex items-center justify-between">
            <h2 className="font-semibold text-[16px] text-on-surface">Bảng đối chiếu kiểm kê</h2>
            <button
              type="button"
              onClick={addProductRow}
              disabled={items.length >= activeProducts.length}
              className="whitespace-nowrap inline-flex items-center gap-1.5 px-3 py-1.5 rounded border border-primary text-primary hover:bg-primary-container/40 font-medium text-[12px] disabled:opacity-50"
            >
              <Plus className="w-4 h-4" />
              <span>Thêm sản phẩm kiểm kê</span>
            </button>
          </div>
        )}
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead className="bg-surface-subtle border-b border-border">
              <tr>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">Mã SP</th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Tên sản phẩm
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">ĐVT</th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  SL hệ thống
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  SL thực tế
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Chênh lệch
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Trạng thái
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Ghi chú
                </th>
                {!isReadOnly && (
                  <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                    Xóa
                  </th>
                )}
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {items.map((item, idx) => {
                const prod = products.find((p) => p.id === item.productId);
                const sys = isReadOnly ? item.systemQty : prod?.quantityOnHand ?? item.systemQty;
                const diff = item.actualQty - sys;
                return (
                  <tr key={item.productId}>
                    <td className="px-4 py-3.5 font-mono text-[13px]">{prod?.code ?? '—'}</td>
                    <td className="px-4 py-3.5 text-[14px] font-medium">
                      {!isReadOnly ? (
                        <select
                          value={item.productId}
                          onChange={(e) => {
                            const nextProd = products.find((p) => p.id === e.target.value);
                            if (nextProd) {
                              updateItem(idx, {
                                productId: nextProd.id,
                                systemQty: nextProd.quantityOnHand,
                                actualQty: nextProd.quantityOnHand,
                              });
                            }
                          }}
                          className="w-full px-2 py-1 rounded border border-border text-[13px]"
                        >
                          {activeProducts.map((p) => (
                            <option key={p.id} value={p.id}>
                              {p.name}
                            </option>
                          ))}
                        </select>
                      ) : (
                        prod?.name ?? '—'
                      )}
                    </td>
                    <td className="px-4 py-3.5 text-[14px]">{prod?.unit ?? '—'}</td>
                    <td className="px-4 py-3.5 text-right tabular-nums text-on-surface-muted font-medium">
                      {formatVnNumber(sys)}
                    </td>
                    <td className="px-4 py-3.5 text-right">
                      {isReadOnly ? (
                        <span className="tabular-nums font-medium">{formatVnNumber(item.actualQty)}</span>
                      ) : (
                        <input
                          type="number"
                          min={0}
                          value={item.actualQty}
                          onChange={(e) =>
                            updateItem(idx, { actualQty: Math.max(0, Number(e.target.value || 0)) })
                          }
                          className="w-24 px-2.5 py-1.5 rounded border border-border text-right text-[14px] tabular-nums focus:outline-none focus:border-primary"
                        />
                      )}
                    </td>
                    <td
                      className={`px-4 py-3.5 text-right tabular-nums font-bold ${
                        diff > 0
                          ? 'text-on-info-container'
                          : diff < 0
                          ? 'text-danger'
                          : 'text-on-success-container'
                      }`}
                    >
                      {diff > 0 ? `+${formatVnNumber(diff)}` : formatVnNumber(diff)}
                    </td>
                    <td className="px-4 py-3.5 whitespace-nowrap">
                      {diff > 0 ? (
                        <span className="px-2.5 py-1 rounded bg-info-container text-on-info-container font-semibold text-[11px]">
                          Thừa hàng
                        </span>
                      ) : diff < 0 ? (
                        <span className="px-2.5 py-1 rounded bg-danger-container text-on-danger-container font-semibold text-[11px]">
                          Thiếu hàng
                        </span>
                      ) : (
                        <span className="px-2.5 py-1 rounded bg-success-container text-on-success-container font-semibold text-[11px]">
                          Khớp số liệu
                        </span>
                      )}
                    </td>
                    <td className="px-4 py-3.5">
                      {isReadOnly ? (
                        <span className="text-[13px] text-on-surface-muted">{item.note || '—'}</span>
                      ) : (
                        <input
                          type="text"
                          value={item.note}
                          onChange={(e) => updateItem(idx, { note: e.target.value })}
                          placeholder="Ghi chú..."
                          className="w-full min-w-[140px] px-2.5 py-1.5 rounded border border-border text-[13px]"
                        />
                      )}
                    </td>
                    {!isReadOnly && (
                      <td className="px-4 py-3.5 text-right">
                        <button
                          type="button"
                          onClick={() => removeRow(idx)}
                          aria-label="Xóa dòng"
                          className="p-1.5 rounded text-danger hover:bg-danger-container"
                        >
                          <Trash2 className="w-4 h-4" />
                        </button>
                      </td>
                    )}
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </section>

      <div className="flex flex-wrap items-center justify-end gap-3">
        <button
          type="button"
          onClick={() => navigate('stocktaking')}
          className="px-4 py-2.5 rounded border border-border bg-surface-card text-on-surface hover:bg-surface-subtle font-medium text-[14px]"
        >
          {isReadOnly ? 'Quay lại' : 'Hủy bỏ'}
        </button>
        {!isReadOnly && (
          <>
            {existing && can('STOCKTAKE_APPROVE') && (
              <button
                type="button"
                onClick={() => {
                  cancelStocktake(existing.id);
                  navigate('stocktaking');
                }}
                className="px-4 py-2.5 rounded border border-danger/30 text-danger hover:bg-danger-container font-medium text-[14px]"
              >
                Hủy phiếu kiểm kê
              </button>
            )}
            <button
              type="button"
              onClick={handleSaveDraft}
              className="px-4 py-2.5 rounded border border-primary text-primary bg-surface-card hover:bg-primary-container/30 font-medium text-[14px]"
            >
              Lưu nháp
            </button>
            {can('STOCKTAKE_APPROVE') && (
              <button
                type="button"
                onClick={() => setConfirmOpen(true)}
                className="px-5 py-2.5 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
              >
                Xác nhận điều chỉnh tồn kho
              </button>
            )}
          </>
        )}
      </div>

      {/* Strong Confirmation Dialog */}
      {confirmOpen && (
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
                  Xác nhận áp dụng kết quả kiểm kê?
                </h2>
                <p className="text-[13px] text-on-surface-muted mt-1">
                  Số lượng thực tế đã kiểm đếm sẽ trở thành số lượng tồn kho chính thức trên hệ
                  thống. Lịch sử điều chỉnh sẽ được lưu lại và không thể hoàn tác.
                </p>
              </div>
            </header>
            <footer className="flex items-center justify-end gap-3 pt-4">
              <button
                type="button"
                onClick={() => setConfirmOpen(false)}
                className="px-4 py-2 rounded border border-border text-on-surface hover:bg-surface-subtle font-medium text-[14px]"
              >
                Kiểm tra lại
              </button>
              <button
                type="button"
                onClick={handleConfirmAdjustment}
                className="px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
              >
                Xác nhận điều chỉnh
              </button>
            </footer>
          </div>
        </div>
      )}
    </div>
  );
}
