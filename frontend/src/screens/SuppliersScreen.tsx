import React, { useState } from 'react';
import { AlertTriangle, Plus, X } from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { Supplier, SupplierStatus } from '../types/wms';

export function SuppliersScreen() {
  const { suppliers, addSupplier, updateSupplier, setSupplierStatus, can } = useWms();

  const [modalOpen, setModalOpen] = useState(false);
  const [editing, setEditing] = useState<Supplier | null>(null);
  const [readOnly, setReadOnly] = useState(false);

  const [code, setCode] = useState('');
  const [contactName, setContactName] = useState('');
  const [name, setName] = useState('');
  const [phone, setPhone] = useState('');
  const [email, setEmail] = useState('');
  const [address, setAddress] = useState('');
  const [status, setStatus] = useState<SupplierStatus>('ACTIVE');
  const [formError, setFormError] = useState('');

  const [deactivateTarget, setDeactivateTarget] = useState<Supplier | null>(null);

  const canManage = can('SUPPLIER_MANAGE');

  const openModal = (sup: Supplier | null, viewOnly = false) => {
    setFormError('');
    setEditing(sup);
    setReadOnly(viewOnly);
    if (sup) {
      setCode(sup.code);
      setContactName(sup.contactName);
      setName(sup.name);
      setPhone(sup.phone);
      setEmail(sup.email);
      setAddress(sup.address);
      setStatus(sup.status);
    } else {
      setCode('');
      setContactName('');
      setName('');
      setPhone('');
      setEmail('');
      setAddress('');
      setStatus('ACTIVE');
    }
    setModalOpen(true);
  };

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    if (readOnly) {
      setModalOpen(false);
      return;
    }
    setFormError('');
    if (!code.trim() || !name.trim()) {
      setFormError('Vui lòng nhập mã và tên nhà cung cấp.');
      return;
    }
    if (editing) {
      try { await updateSupplier(editing.id, {
        code: code.trim().toUpperCase(),
        contactName: contactName.trim(),
        name: name.trim(),
        phone: phone.trim(),
        email: email.trim(),
        address: address.trim(),
        status,
      }); } catch (error) { setFormError(error instanceof Error ? error.message : 'Không thể cập nhật nhà cung cấp.'); return; }
      setModalOpen(false);
    } else {
      const res = await addSupplier({
        code,
        contactName: contactName.trim(),
        name: name.trim(),
        phone: phone.trim(),
        email: email.trim(),
        address: address.trim(),
        status: 'ACTIVE',
      });
      if (!res.ok) {
        setFormError(res.error ?? 'Không thể thêm nhà cung cấp.');
        return;
      }
      setModalOpen(false);
    }
  };

  return (
    <>
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
            Quản lý nhà cung cấp
          </h1>
          <p className="text-[14px] text-on-surface-muted">
            Quản lý thông tin đối tác cung ứng hàng hóa cho các phiếu nhập kho.
          </p>
        </div>
        {canManage && (
          <button
            type="button"
            onClick={() => openModal(null, false)}
            className="whitespace-nowrap inline-flex items-center gap-2 px-4 py-2.5 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px] shrink-0"
          >
            <Plus className="w-[18px] h-[18px]" />
            <span>Thêm nhà cung cấp</span>
          </button>
        )}
      </div>

      <section className="bg-surface-card border border-border rounded-md overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead className="bg-surface-subtle border-b border-border">
              <tr>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">Mã NCC</th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Tên nhà cung cấp
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Người liên hệ
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Số điện thoại
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">Email</th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">Địa chỉ</th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Trạng thái
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase text-right">
                  Thao tác
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {suppliers.map((s) => {
                const isActive = s.status === 'ACTIVE';
                const statusBadge =
                  s.status === 'ACTIVE'
                    ? 'bg-success-container text-on-success-container'
                    : s.status === 'INACTIVE'
                    ? 'bg-warning-container text-on-warning-container'
                    : 'bg-danger-container text-on-danger-container';
                return (
                  <tr key={s.id} className="hover:bg-surface">
                    <td
                      className={`px-4 py-3.5 font-mono text-[13px] ${
                        isActive ? 'text-on-surface' : 'text-on-surface-muted'
                      }`}
                    >
                      {s.code}
                    </td>
                    <td
                      className={`px-4 py-3.5 text-[14px] font-medium ${
                        isActive ? 'text-on-surface' : 'text-on-surface-muted'
                      }`}
                    >
                      {s.name}
                    </td>
                    <td
                      className={`px-4 py-3.5 text-[14px] ${
                        isActive ? 'text-on-surface' : 'text-on-surface-muted'
                      }`}
                    >
                      {s.contactName}
                    </td>
                    <td
                      className={`px-4 py-3.5 text-[14px] tabular-nums ${
                        isActive ? 'text-on-surface' : 'text-on-surface-muted'
                      }`}
                    >
                      {s.phone}
                    </td>
                    <td className="px-4 py-3.5 text-[13px] text-on-surface-muted">{s.email}</td>
                    <td className="px-4 py-3.5 text-[13px] text-on-surface-muted">{s.address}</td>
                    <td className="px-4 py-3.5">
                      <span
                        className={`px-2.5 py-1 whitespace-nowrap rounded font-medium text-[12px] ${statusBadge}`}
                      >
                        {s.status}
                      </span>
                    </td>
                    <td className="px-4 py-3.5 text-right space-x-1.5 whitespace-nowrap">
                      {s.status === 'TERMINATED' || !canManage ? (
                        <button
                          type="button"
                          onClick={() => openModal(s, true)}
                          className="px-2.5 py-1.5 rounded border border-border hover:bg-surface-subtle text-[12px] font-medium"
                        >
                          Xem
                        </button>
                      ) : (
                        <>
                          <button
                            type="button"
                            onClick={() => openModal(s, false)}
                            className="px-2.5 py-1.5 rounded border border-border hover:bg-surface-subtle text-[12px] font-medium"
                          >
                            Chỉnh sửa
                          </button>
                          {s.status === 'ACTIVE' && (
                            <button
                              type="button"
                              onClick={() => setDeactivateTarget(s)}
                              className="px-2.5 py-1.5 rounded border border-danger/30 text-danger hover:bg-danger-container text-[12px] font-medium"
                            >
                              Ngừng sử dụng
                            </button>
                          )}
                        </>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </section>

      {/* Add/Edit Supplier Modal */}
      {modalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-on-surface/40">
          <div className="bg-surface-card border border-border rounded-md p-6 max-w-lg w-full shadow-xl">
            <header className="flex items-center justify-between pb-4 border-b border-border mb-4">
              <h2 className="font-semibold text-[18px] text-on-surface">Thông tin nhà cung cấp</h2>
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
                    Mã nhà cung cấp <span className="text-danger">*</span>
                  </span>
                  <input
                    type="text"
                    required
                    disabled={readOnly}
                    value={code}
                    onChange={(e) => setCode(e.target.value)}
                    placeholder="VD: NCC-005"
                    className="px-3 py-2 rounded border border-border text-[14px] font-mono focus:outline-none focus:border-primary disabled:bg-surface-subtle"
                  />
                </label>
                <label className="flex flex-col gap-1.5">
                  <span className="text-[12px] font-medium text-on-surface">Người liên hệ</span>
                  <input
                    type="text"
                    disabled={readOnly}
                    value={contactName}
                    onChange={(e) => setContactName(e.target.value)}
                    placeholder="Họ và tên người phụ trách"
                    className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary disabled:bg-surface-subtle"
                  />
                </label>
              </div>

              <label className="flex flex-col gap-1.5">
                <span className="text-[12px] font-medium text-on-surface">
                  Tên nhà cung cấp <span className="text-danger">*</span>
                </span>
                <input
                  type="text"
                  required
                  disabled={readOnly}
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="Nhập tên công ty / đơn vị"
                  className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary disabled:bg-surface-subtle"
                />
              </label>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <label className="flex flex-col gap-1.5">
                  <span className="text-[12px] font-medium text-on-surface">Số điện thoại</span>
                  <input
                    type="tel"
                    disabled={readOnly}
                    value={phone}
                    onChange={(e) => setPhone(e.target.value)}
                    placeholder="09xx xxx xxx"
                    className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary disabled:bg-surface-subtle"
                  />
                </label>
                <label className="flex flex-col gap-1.5">
                  <span className="text-[12px] font-medium text-on-surface">Email</span>
                  <input
                    type="email"
                    disabled={readOnly}
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="contact@company.vn"
                    className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary disabled:bg-surface-subtle"
                  />
                </label>
              </div>

              <label className="flex flex-col gap-1.5">
                <span className="text-[12px] font-medium text-on-surface">Địa chỉ</span>
                <input
                  type="text"
                  disabled={readOnly}
                  value={address}
                  onChange={(e) => setAddress(e.target.value)}
                  placeholder="Địa chỉ trụ sở / kho hàng"
                  className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary disabled:bg-surface-subtle"
                />
              </label>

              {editing && !readOnly && (
                <label className="flex flex-col gap-1.5">
                  <span className="text-[12px] font-medium text-on-surface">Trạng thái</span>
                  <select
                    value={status}
                    onChange={(e) => setStatus(e.target.value as SupplierStatus)}
                    className="px-3 py-2 rounded border border-border text-[14px] focus:outline-none focus:border-primary"
                  >
                    <option value="ACTIVE">ACTIVE</option>
                    <option value="INACTIVE">INACTIVE</option>
                    <option value="TERMINATED">TERMINATED</option>
                  </select>
                </label>
              )}

              <footer className="flex items-center justify-end gap-3 pt-3 border-t border-border">
                <button
                  type="button"
                  onClick={() => setModalOpen(false)}
                  className="px-4 py-2 rounded border border-border text-on-surface hover:bg-surface-subtle font-medium text-[14px]"
                >
                  {readOnly ? 'Đóng' : 'Hủy bỏ'}
                </button>
                {!readOnly && (
                  <button
                    type="submit"
                    className="px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
                  >
                    Lưu nhà cung cấp
                  </button>
                )}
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
                  Ngừng sử dụng nhà cung cấp {deactivateTarget.code}?
                </h2>
                <p className="text-[13px] text-on-surface-muted mt-1">
                  Nhà cung cấp sẽ chuyển sang trạng thái INACTIVE và không thể chọn khi lập phiếu nhập mới.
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
                  setSupplierStatus(deactivateTarget.id, 'INACTIVE');
                  setDeactivateTarget(null);
                }}
                className="px-4 py-2 rounded bg-danger text-on-danger font-medium text-[14px]"
              >
                Xác nhận
              </button>
            </footer>
          </div>
        </div>
      )}
    </>
  );
}
