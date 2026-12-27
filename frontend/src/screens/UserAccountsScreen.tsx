import React, { useState } from 'react';
import { Ban, UserPlus } from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { ROLE_LABELS } from '../data/seedData';
import { UserAccount } from '../types/wms';

export function UserAccountsScreen() {
  const { accounts, navigate, setAccountStatus } = useWms();

  const [toggleTarget, setToggleTarget] = useState<UserAccount | null>(null);

  return (
    <>
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
            Quản lý tài khoản
          </h1>
          <p className="text-[14px] text-on-surface-muted">
            Quản lý người dùng, cấp tài khoản mới, vai trò và phân quyền chi tiết trong hệ thống.
          </p>
        </div>
        <button
          type="button"
          onClick={() => navigate('account-create')}
          className="whitespace-nowrap inline-flex items-center gap-2 px-4 py-2.5 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px] shrink-0"
        >
          <UserPlus className="w-[18px] h-[18px]" />
          <span>Tạo tài khoản</span>
        </button>
      </div>

      <section className="bg-surface-card border border-border rounded-md overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead className="bg-surface-subtle border-b border-border">
              <tr>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Tên đăng nhập
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Họ và tên
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Email
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Số điện thoại
                </th>
                <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                  Vai trò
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
              {accounts.map((acc) => {
                const isActive = acc.status === 'ACTIVE';
                const primaryRole = acc.roles[0];
                const roleBadge =
                  primaryRole === 'WAREHOUSE_MANAGER'
                    ? 'bg-primary-container text-on-primary-container'
                    : primaryRole === 'WAREHOUSE_STAFF'
                    ? 'bg-info-container text-on-info-container'
                    : 'bg-surface-subtle text-on-surface';
                return (
                  <tr key={acc.id} className="hover:bg-surface">
                    <td className="px-4 py-3.5 font-mono text-[13px]">
                      <button
                        type="button"
                        onClick={() => navigate('account-detail', { accountId: acc.id })}
                        className="text-primary hover:underline font-medium"
                      >
                        {acc.username}
                      </button>
                    </td>
                    <td
                      className={`px-4 py-3.5 text-[14px] font-medium ${
                        isActive ? 'text-on-surface' : 'text-on-surface-muted'
                      }`}
                    >
                      {acc.fullName}
                    </td>
                    <td className="px-4 py-3.5 text-[13px] text-on-surface-muted">{acc.email}</td>
                    <td
                      className={`px-4 py-3.5 text-[13px] tabular-nums ${
                        isActive ? 'text-on-surface' : 'text-on-surface-muted'
                      }`}
                    >
                      {acc.phone}
                    </td>
                    <td className="px-4 py-3.5">
                      <span className={`px-2.5 py-0.5 rounded font-medium text-[11px] ${roleBadge}`}>
                        {primaryRole ? ROLE_LABELS[primaryRole] : 'Chưa gán'}
                      </span>
                    </td>
                    <td className="px-4 py-3.5">
                      {isActive ? (
                        <span className="px-2.5 py-1 whitespace-nowrap rounded bg-success-container text-on-success-container font-medium text-[12px]">
                          ACTIVE
                        </span>
                      ) : (
                        <span className="px-2.5 py-1 whitespace-nowrap rounded bg-danger-container text-on-danger-container font-medium text-[12px]">
                          DISABLED
                        </span>
                      )}
                    </td>
                    <td className="px-4 py-3.5 text-right space-x-1.5 whitespace-nowrap">
                      <button
                        type="button"
                        onClick={() => navigate('account-detail', { accountId: acc.id })}
                        className="px-2.5 py-1.5 rounded border border-border hover:bg-surface-subtle font-medium text-[12px]"
                      >
                        Chi tiết &amp; Phân quyền
                      </button>
                      {isActive ? (
                        primaryRole !== 'ADMIN' && (
                          <button
                            type="button"
                            onClick={() => setToggleTarget(acc)}
                            className="px-2.5 py-1.5 rounded border border-danger/30 text-danger hover:bg-danger-container font-medium text-[12px]"
                          >
                            Vô hiệu hóa
                          </button>
                        )
                      ) : (
                        <button
                          type="button"
                          onClick={() => setAccountStatus(acc.id, 'ACTIVE')}
                          className="px-2.5 py-1.5 rounded border border-success/40 text-on-success-container hover:bg-success-container font-medium text-[12px]"
                        >
                          Kích hoạt
                        </button>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </section>

      {/* Disable Confirmation Dialog */}
      {toggleTarget && (
        <div
          role="alertdialog"
          className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-on-surface/40"
        >
          <div className="bg-surface-card border border-border rounded-md p-6 max-w-md w-full shadow-xl">
            <header className="flex items-start gap-3 mb-3">
              <span className="w-10 h-10 rounded-full bg-danger-container text-danger flex items-center justify-center shrink-0">
                <Ban className="w-5 h-5" />
              </span>
              <div>
                <h2 className="font-semibold text-[16px] text-on-surface">
                  Vô hiệu hóa tài khoản {toggleTarget.username}?
                </h2>
                <p className="text-[13px] text-on-surface-muted mt-1">
                  Tài khoản sẽ chuyển sang trạng thái DISABLED và không thể đăng nhập vào hệ thống.
                </p>
              </div>
            </header>
            <footer className="flex items-center justify-end gap-3 pt-4">
              <button
                type="button"
                onClick={() => setToggleTarget(null)}
                className="px-4 py-2 rounded border border-border text-on-surface hover:bg-surface-subtle font-medium text-[14px]"
              >
                Hủy bỏ
              </button>
              <button
                type="button"
                onClick={() => {
                  setAccountStatus(toggleTarget.id, 'DISABLED');
                  setToggleTarget(null);
                }}
                className="px-4 py-2 rounded bg-danger text-on-danger font-medium text-[14px]"
              >
                Xác nhận vô hiệu hóa
              </button>
            </footer>
          </div>
        </div>
      )}
    </>
  );
}
