import React, { useEffect, useMemo, useState } from 'react';
import { AlertCircle, ArrowLeft, Plus, Trash2 } from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { formatVnNumber } from '../data/seedData';
import { StockDocumentLine, StockDocumentType } from '../types/wms';

export function StockDocumentFormScreen() {
  const {
    products,
    suppliers,
    stockDocuments,
    screenParams,
    navigate,
    saveStockDocument,
  } = useWms();

  const editingDoc = useMemo(
    () => (screenParams.docId ? stockDocuments.find((d) => d.id === screenParams.docId) : undefined),
    [screenParams.docId, stockDocuments]
  );

  const activeProducts = useMemo(() => products.filter((p) => p.status === 'ACTIVE'), [products]);
  const activeSuppliers = useMemo(() => suppliers.filter((s) => s.status === 'ACTIVE'), [suppliers]);

  const initialType: StockDocumentType = editingDoc?.type ?? screenParams.docType ?? 'IMPORT';
  const nextCode = (type: StockDocumentType) => {
    const prefix = type === 'IMPORT' ? 'PN' : 'PX';
    const year = new Date().getFullYear();
    const numbers = stockDocuments
      .map((doc) => new RegExp(`^${prefix}-${year}-(\\d+)$`, 'i').exec(doc.code)?.[1])
      .filter((value): value is string => Boolean(value))
      .map(Number);
    const sequence = Math.max(0, ...numbers) + 1;
    return `${prefix}-${year}-${String(sequence).padStart(4, '0')}`;
  };

  const [docType, setDocType] = useState<StockDocumentType>(initialType);
  const [code, setCode] = useState(
    editingDoc?.code ?? nextCode(initialType)
  );
  const [dateStr, setDateStr] = useState(editingDoc?.date ?? '03/12/2026');
  const [supplierId, setSupplierId] = useState(
    editingDoc?.supplierId ?? activeSuppliers[0]?.id ?? ''
  );
  const [note, setNote] = useState(editingDoc?.note ?? '');
  const [lines, setLines] = useState<StockDocumentLine[]>(
    editingDoc?.lines ?? [
      { productId: activeProducts[0]?.id ?? '', quantity: 200 },
      { productId: activeProducts[1]?.id ?? '', quantity: 100 },
    ]
  );
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  useEffect(() => {
    if (editingDoc) return;
    setCode(nextCode(docType));
  }, [docType, editingDoc]);

  const validate = (currentLines: StockDocumentLine[], currentType: StockDocumentType): string | null => {
    if (!code.trim()) return 'Vui lòng nhập mã chứng từ.';
    if (stockDocuments.some((doc) => doc.id !== editingDoc?.id && doc.code.toLowerCase() === code.trim().toLowerCase())) {
      return 'Mã chứng từ đã tồn tại.';
    }
    const dateMatch = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(dateStr.trim());
    if (!dateMatch) return 'Ngày chứng từ phải có định dạng DD/MM/YYYY.';
    const [, day, month, year] = dateMatch;
    const parsedDate = new Date(Number(year), Number(month) - 1, Number(day));
    if (parsedDate.getFullYear() !== Number(year) || parsedDate.getMonth() !== Number(month) - 1 || parsedDate.getDate() !== Number(day)) {
      return 'Ngày chứng từ không hợp lệ.';
    }
    if (currentType === 'IMPORT' && !supplierId) return 'Vui lòng chọn nhà cung cấp cho phiếu nhập.';
    if (currentLines.length === 0) return 'Chứng từ phải có ít nhất một dòng sản phẩm.';
    const seen = new Set<string>();
    for (const line of currentLines) {
      const prod = products.find((p) => p.id === line.productId);
      if (!prod) return 'Sản phẩm không hợp lệ.';
      if (seen.has(prod.id)) {
        return `Không được chọn trùng sản phẩm (${prod.code}) trong cùng một chứng từ.`;
      }
      seen.add(prod.id);
      if (!Number.isInteger(line.quantity) || !Number.isFinite(line.quantity) || line.quantity <= 0) {
        return 'Số lượng nhập/xuất phải là số nguyên lớn hơn 0.';
      }
      if (currentType === 'EXPORT' && line.quantity > prod.quantityOnHand) {
        return `Số lượng xuất của sản phẩm ${prod.code} (${formatVnNumber(
          line.quantity
        )}) vượt quá tồn kho khả dụng (${formatVnNumber(prod.quantityOnHand)}).`;
      }
    }
    return null;
  };

  const handleTypeSwitch = (nextType: StockDocumentType) => {
    setDocType(nextType);
    setErrorMsg(validate(lines, nextType));
  };

  const updateLine = (idx: number, patch: Partial<StockDocumentLine>) => {
    const next = lines.map((l, i) => (i === idx ? { ...l, ...patch } : l));
    setLines(next);
    setErrorMsg(validate(next, docType));
  };

  const removeLine = (idx: number) => {
    const next = lines.filter((_, i) => i !== idx);
    setLines(next);
    setErrorMsg(validate(next, docType));
  };

  const addLine = () => {
    const unused = activeProducts.find((p) => !lines.some((l) => l.productId === p.id)) ?? activeProducts[0];
    if (!unused) return;
    const next = [...lines, { productId: unused.id, quantity: 10 }];
    setLines(next);
    setErrorMsg(validate(next, docType));
  };

  const handleSave = async (submitForCheck: boolean) => {
    const err = validate(lines, docType);
    if (err) {
      setErrorMsg(err);
      return;
    }
    try {
    const id = await saveStockDocument({
      id: editingDoc?.id,
      code,
      type: docType,
      supplierId: docType === 'IMPORT' ? supplierId : undefined,
      date: dateStr,
      isoDate: `${dateStr.slice(6, 10)}-${dateStr.slice(3, 5)}-${dateStr.slice(0, 2)}`,
      note,
      lines,
      submitForCheck,
    });
    navigate('stock-document-detail', { docId: id });
    } catch (error) { setErrorMsg(error instanceof Error ? error.message : 'Không thể lưu chứng từ.'); }
  };

  const isImp = docType === 'IMPORT';

  return (
    <div className="flex flex-col gap-6 max-w-6xl">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-start gap-3">
          <button
            type="button"
            onClick={() => navigate('stock-documents')}
            aria-label="Quay lại danh sách"
            className="mt-0.5 p-2 rounded border border-border bg-surface-card text-on-surface-muted hover:bg-surface-subtle"
          >
            <ArrowLeft className="w-4 h-4" />
          </button>
          <div>
            <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
              {editingDoc
                ? `Chỉnh sửa ${isImp ? 'phiếu nhập kho' : 'phiếu xuất kho'}`
                : isImp
                ? 'Lập phiếu nhập kho'
                : 'Lập phiếu xuất kho'}
            </h1>
            <p className="text-[14px] text-on-surface-muted">
              Bản nháp không làm thay đổi số lượng tồn kho cho đến khi được xác nhận hoàn tất.
            </p>
          </div>
        </div>

        {/* Variant Switcher */}
        <div className="inline-flex rounded border border-border bg-surface-card p-1 shrink-0">
          <button
            type="button"
            onClick={() => handleTypeSwitch('IMPORT')}
            className={`whitespace-nowrap px-3.5 py-1.5 rounded text-[12px] font-medium transition-colors ${
              isImp
                ? 'bg-primary text-on-primary'
                : 'text-on-surface-muted hover:text-on-surface'
            }`}
          >
            Phiếu nhập kho (IMPORT)
          </button>
          <button
            type="button"
            onClick={() => handleTypeSwitch('EXPORT')}
            className={`whitespace-nowrap px-3.5 py-1.5 rounded text-[12px] font-medium transition-colors ${
              !isImp
                ? 'bg-primary text-on-primary'
                : 'text-on-surface-muted hover:text-on-surface'
            }`}
          >
            Phiếu xuất kho (EXPORT)
          </button>
        </div>
      </div>

      {errorMsg && (
        <div
          role="alert"
          className="rounded p-3.5 bg-danger-container border border-danger/30 text-on-danger-container flex items-center gap-2.5"
        >
          <AlertCircle className="w-5 h-5 shrink-0" />
          <span className="text-[13px] font-medium">{errorMsg}</span>
        </div>
      )}

      {/* Header Form */}
      <section className="bg-surface-card border border-border rounded-md p-5 grid grid-cols-1 md:grid-cols-3 gap-5">
        <label className="flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">
            Mã chứng từ <span className="text-danger">*</span>
          </span>
          <input
            type="text"
            value={code}
            onChange={(e) => setCode(e.target.value)}
            className="px-3 py-2 rounded border border-border font-mono text-[14px] focus:outline-none focus:border-primary"
          />
        </label>

        <label className="flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">
            Ngày chứng từ <span className="text-danger">*</span>
          </span>
          <input
            type="text"
            value={dateStr}
            onChange={(e) => setDateStr(e.target.value)}
            className="px-3 py-2 rounded border border-border text-[14px] tabular-nums focus:outline-none focus:border-primary"
          />
        </label>

        {isImp && (
          <label className="flex flex-col gap-1.5">
            <span className="text-[12px] font-medium text-on-surface">
              Nhà cung cấp <span className="text-danger">*</span>
            </span>
            <select
              value={supplierId}
              onChange={(e) => setSupplierId(e.target.value)}
              className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
            >
              {activeSuppliers.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.code} — {s.name}
                </option>
              ))}
            </select>
          </label>
        )}

        <label className="md:col-span-3 flex flex-col gap-1.5">
          <span className="text-[12px] font-medium text-on-surface">Ghi chú</span>
          <input
            type="text"
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="Nhập ghi chú chứng từ (nếu có)..."
            className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
          />
        </label>
      </section>

      {/* Product Detail Rows */}
      <section className="bg-surface-card border border-border rounded-md overflow-hidden">
        <div className="px-5 py-4 border-b border-border flex items-center justify-between gap-3">
          <h2 className="font-semibold text-[16px] text-on-surface">Chi tiết sản phẩm</h2>
          <button
            type="button"
            onClick={addLine}
            className="whitespace-nowrap inline-flex items-center gap-1.5 px-3 py-1.5 rounded border border-primary text-primary hover:bg-primary-container/40 font-medium text-[12px]"
          >
            <Plus className="w-4 h-4" />
            <span>Thêm dòng sản phẩm</span>
          </button>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead className="bg-surface-subtle border-b border-border">
              <tr>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Sản phẩm
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Mã sản phẩm
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Đơn vị tính
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Số lượng hiện tại
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  {isImp ? 'Số lượng nhập' : 'Số lượng xuất'}
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Thao tác
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {lines.map((line, idx) => {
                const prod = products.find((p) => p.id === line.productId);
                return (
                  <tr key={idx}>
                    <td className="px-4 py-3">
                      <select
                        value={line.productId}
                        onChange={(e) => updateLine(idx, { productId: e.target.value })}
                        className="w-full px-2.5 py-1.5 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
                      >
                        {activeProducts.map((p) => (
                          <option key={p.id} value={p.id}>
                            {p.name}
                          </option>
                        ))}
                      </select>
                    </td>
                    <td className="px-4 py-3 font-mono text-[13px] text-on-surface">
                      {prod?.code ?? '—'}
                    </td>
                    <td className="px-4 py-3 text-[14px] text-on-surface">{prod?.unit ?? '—'}</td>
                    <td className="px-4 py-3 text-[14px] text-right tabular-nums text-on-surface-muted">
                      {prod ? formatVnNumber(prod.quantityOnHand) : '0'}
                    </td>
                    <td className="px-4 py-3 text-right">
                      <input
                        type="number"
                        min={1}
                        value={Number.isNaN(line.quantity) ? '' : line.quantity}
                        // Đang gõ dở (vd "-") thì value rỗng: giữ NaN để không mất dấu trừ và vẫn báo lỗi.
                        onChange={(e) =>
                          updateLine(idx, { quantity: e.target.value === '' ? NaN : Number(e.target.value) })
                        }
                        className="w-28 px-2.5 py-1.5 rounded border border-border text-right text-[14px] tabular-nums focus:outline-none focus:border-primary"
                      />
                    </td>
                    <td className="px-4 py-3 text-right">
                      <button
                        type="button"
                        onClick={() => removeLine(idx)}
                        aria-label="Xóa dòng"
                        className="p-1.5 rounded text-danger hover:bg-danger-container"
                      >
                        <Trash2 className="w-[18px] h-[18px]" />
                      </button>
                    </td>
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
          onClick={() => navigate('stock-documents')}
          className="px-4 py-2.5 rounded border border-border bg-surface-card text-on-surface hover:bg-surface-subtle font-medium text-[14px]"
        >
          Hủy thao tác
        </button>
        <button
          type="button"
          onClick={() => handleSave(false)}
          className="px-4 py-2.5 rounded border border-primary text-primary bg-surface-card hover:bg-primary-container/30 font-medium text-[14px]"
        >
          Lưu nháp
        </button>
        <button
          type="button"
          onClick={() => handleSave(true)}
          className="px-5 py-2.5 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
        >
          Gửi xác nhận
        </button>
      </div>
    </div>
  );
}
