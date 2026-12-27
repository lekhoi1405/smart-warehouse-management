import React, { useEffect, useMemo, useState } from "react";
import { useWms } from "../context/WmsContext";
import {
  ALL_PERMISSIONS,
  ROLE_LABELS,
  ROLE_PERMISSIONS,
  getEffectivePermissions,
  getInitials,
} from "../data/seedData";
import { PermissionCode, RoleCode } from "../types/wms";

export function AccountDetailScreen() {
  const {
    accounts,
    screenParams,
    navigate,
    setAccountStatus,
    updateAccountRoles,
    updateAccountPermissions,
  } = useWms();

  const account = useMemo(
    () =>
      accounts.find((a) => a.id === screenParams.accountId) ??
      accounts.find((a) => a.username === "nam.lh") ??
      accounts[0],
    [accounts, screenParams.accountId],
  );

  const [activeTab, setActiveTab] = useState<"info" | "roles" | "perms">(
    "perms",
  );
  const [selectedRoles, setSelectedRoles] = useState<RoleCode[]>(
    account?.roles ?? [],
  );
  const [directGrants, setDirectGrants] = useState<PermissionCode[]>(
    account?.directGrants ?? [],
  );
  const [directRevokes, setDirectRevokes] = useState<PermissionCode[]>(
    account?.directRevokes ?? [],
  );

  useEffect(() => {
    if (!account) return;
    setSelectedRoles(account.roles);
    setDirectGrants(account.directGrants);
    setDirectRevokes(account.directRevokes);
  }, [account]);

  if (!account) return null;

  const draftAccount = {
    ...account,
    roles: selectedRoles,
    directGrants,
    directRevokes,
  };
  const effectivePermissions = getEffectivePermissions(draftAccount);

  const toggleRole = (r: RoleCode) => {
    setSelectedRoles((prev) =>
      prev.includes(r)
        ? prev.length > 1
          ? prev.filter((x) => x !== r)
          : prev
        : [...prev, r],
    );
  };

  const togglePermission = (
    code: PermissionCode,
    currentlyGranted: boolean,
  ) => {
    const isInherited = selectedRoles.some((r) =>
      ROLE_PERMISSIONS[r].includes(code),
    );
    if (currentlyGranted) {
      // Revoke it
      if (isInherited) {
        setDirectGrants((g) => g.filter((x) => x !== code));
        setDirectRevokes((r) => (r.includes(code) ? r : [...r, code]));
      } else {
        setDirectGrants((g) => g.filter((x) => x !== code));
      }
    } else {
      // Grant it
      if (isInherited) {
        setDirectRevokes((r) => r.filter((x) => x !== code));
      } else {
        setDirectRevokes((r) => r.filter((x) => x !== code));
        setDirectGrants((g) => (g.includes(code) ? g : [...g, code]));
      }
    }
  };

  const primaryRole = account.roles[0];

  return (
    <div className="flex flex-col gap-6 max-w-5xl">
      {/* Account Summary Banner */}
      <section className="bg-surface-card border border-border rounded-md p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="flex items-center gap-4">
          <div className="w-12 h-12 rounded-full bg-primary-container text-on-primary-container flex items-center justify-center font-semibold text-[18px] shrink-0">
            {getInitials(account.fullName)}
          </div>
          <div>
            <div className="flex items-center gap-2.5">
              <h1 className="font-semibold text-[18px] text-on-surface">
                {account.fullName}
              </h1>
              <span
                className={`px-2.5 py-0.5 whitespace-nowrap rounded font-semibold text-[11px] ${
                  account.status === "ACTIVE"
                    ? "bg-success-container text-on-success-container"
                    : "bg-danger-container text-on-danger-container"
                }`}
              >
                {account.status}
              </span>
            </div>
            <p className="text-[13px] text-on-surface-muted">
              Tên đăng nhập:{" "}
              <strong className="font-mono text-on-surface">
                {account.username}
              </strong>{" "}
              • Vai trò:{" "}
              <strong className="text-on-surface">
                {primaryRole
                  ? `${ROLE_LABELS[primaryRole]} (${primaryRole})`
                  : "Chưa gán"}
              </strong>
            </p>
          </div>
        </div>
        {account.status === "ACTIVE" ? (
          <button
            type="button"
            onClick={() => setAccountStatus(account.id, "DISABLED")}
            className="whitespace-nowrap px-4 py-2 rounded border border-danger/30 text-danger hover:bg-danger-container font-medium text-[12px]"
          >
            Vô hiệu hóa tài khoản
          </button>
        ) : (
          <button
            type="button"
            onClick={() => setAccountStatus(account.id, "ACTIVE")}
            className="whitespace-nowrap px-4 py-2 rounded border border-success/40 text-on-success-container hover:bg-success-container font-medium text-[12px]"
          >
            Kích hoạt tài khoản
          </button>
        )}
      </section>

      {/* Tabs + Quick Account Selector */}
      <div className="border-b border-border flex flex-wrap items-center justify-between gap-4">
        <div className="flex items-center gap-6">
          <button
            type="button"
            onClick={() => setActiveTab("info")}
            className={`whitespace-nowrap pb-3 border-b-2 font-medium text-[14px] transition-colors ${
              activeTab === "info"
                ? "border-primary text-primary"
                : "border-transparent text-on-surface-muted hover:text-on-surface"
            }`}
          >
            Thông tin tài khoản
          </button>
          <button
            type="button"
            onClick={() => setActiveTab("roles")}
            className={`whitespace-nowrap pb-3 border-b-2 font-medium text-[14px] transition-colors ${
              activeTab === "roles"
                ? "border-primary text-primary"
                : "border-transparent text-on-surface-muted hover:text-on-surface"
            }`}
          >
            Vai trò
          </button>
          <button
            type="button"
            onClick={() => setActiveTab("perms")}
            className={`whitespace-nowrap pb-3 border-b-2 font-medium text-[14px] transition-colors ${
              activeTab === "perms"
                ? "border-primary text-primary"
                : "border-transparent text-on-surface-muted hover:text-on-surface"
            }`}
          >
            Quyền hạn
          </button>
        </div>

        <div className="flex items-center gap-2 pb-2">
          <span className="text-[12px] text-on-surface-muted">Tài khoản:</span>
          <select
            aria-label="Chọn tài khoản"
            value={account.id}
            onChange={(e) =>
              navigate("account-detail", { accountId: e.target.value })
            }
            className="px-2.5 py-1 rounded border border-border text-[12px] font-mono bg-surface-card focus:outline-none focus:border-primary"
          >
            {accounts.map((a) => (
              <option key={a.id} value={a.id}>
                {a.username} ({a.fullName})
              </option>
            ))}
          </select>
        </div>
      </div>

      {/* Tab 1: Info */}
      {activeTab === "info" && (
        <section className="bg-surface-card border border-border rounded-md p-6 grid grid-cols-1 sm:grid-cols-2 gap-5">
          <div>
            <span className="text-[11px] font-medium text-on-surface-muted">
              Tên đăng nhập
            </span>
            <p className="font-mono text-[14px] text-on-surface mt-1">
              {account.username}
            </p>
          </div>
          <div>
            <span className="text-[11px] font-medium text-on-surface-muted">
              Họ và tên
            </span>
            <p className="text-[14px] text-on-surface mt-1">
              {account.fullName}
            </p>
          </div>
          <div>
            <span className="text-[11px] font-medium text-on-surface-muted">
              Email
            </span>
            <p className="text-[14px] text-on-surface mt-1">{account.email}</p>
          </div>
          <div>
            <span className="text-[11px] font-medium text-on-surface-muted">
              Số điện thoại
            </span>
            <p className="text-[14px] text-on-surface tabular-nums mt-1">
              {account.phone}
            </p>
          </div>
          <div>
            <span className="text-[11px] font-medium text-on-surface-muted">
              Trạng thái
            </span>
            <p
              className={`text-[14px] font-medium mt-1 ${
                account.status === "ACTIVE"
                  ? "text-on-success-container"
                  : "text-danger"
              }`}
            >
              {account.status === "ACTIVE"
                ? "Đang hoạt động (ACTIVE)"
                : "Đã khóa (DISABLED)"}
            </p>
          </div>
          <div>
            <span className="text-[11px] font-medium text-on-surface-muted">
              Vai trò hiện tại
            </span>
            <p className="text-[14px] text-on-surface mt-1">
              {account.roles.map((r) => `${r} (${ROLE_LABELS[r]})`).join(", ")}
            </p>
          </div>
        </section>
      )}

      {/* Tab 2: Roles */}
      {activeTab === "roles" && (
        <section className="bg-surface-card border border-border rounded-md p-6 flex flex-col gap-4">
          <p className="text-[14px] text-on-surface-muted">
            Chọn vai trò để thay thế tập vai trò được gán cho tài khoản này
            (không tạo mới định nghĩa vai trò).
          </p>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            {(
              ["WAREHOUSE_STAFF", "WAREHOUSE_MANAGER", "ADMIN"] as RoleCode[]
            ).map((r) => {
              const checked = selectedRoles.includes(r);
              return (
                <label
                  key={r}
                  className={`p-4 rounded border flex items-start gap-3 cursor-pointer transition-colors ${
                    checked
                      ? "border-primary bg-primary-container/20"
                      : "border-border"
                  }`}
                >
                  <input
                    type="checkbox"
                    checked={checked}
                    onChange={() => toggleRole(r)}
                    className="mt-1 rounded border-border text-primary"
                  />
                  <div>
                    <span className="font-medium text-[14px] block">
                      {ROLE_LABELS[r]}
                    </span>
                    <span className="font-mono text-[11px] text-on-surface-muted">
                      {r}
                    </span>
                  </div>
                </label>
              );
            })}
          </div>
          <div className="flex justify-end pt-2">
            <button
              type="button"
              onClick={() => updateAccountRoles(account.id, selectedRoles)}
              className="px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px]"
            >
              Cập nhật vai trò
            </button>
          </div>
        </section>
      )}

      {/* Tab 3: Permissions */}
      {activeTab === "perms" && (
        <section className="bg-surface-card border border-border rounded-md overflow-hidden">
          <div className="px-5 py-4 border-b border-border flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="font-semibold text-[16px] text-on-surface">
                Phân quyền chi tiết (Effective Permissions)
              </h2>
              <p className="text-[13px] text-on-surface-muted">
                Phân biệt rõ quyền kế thừa từ vai trò và quyền cấp/thu hồi trực
                tiếp.
              </p>
            </div>
            <button
              type="button"
              onClick={() =>
                updateAccountPermissions(
                  account.id,
                  directGrants,
                  directRevokes,
                )
              }
              className="px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[12px]"
            >
              Lưu thay đổi quyền
            </button>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead className="bg-surface-subtle border-b border-border">
                <tr>
                  <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                    Mã quyền
                  </th>
                  <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                    Mô tả nghiệp vụ
                  </th>
                  <th className="px-4 py-3 text-[12px] font-medium text-on-surface-muted uppercase">
                    Nguồn cấp quyền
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
                {ALL_PERMISSIONS.map((permDef) => {
                  const eff = effectivePermissions.find(
                    (e) => e.code === permDef.code,
                  )!;
                  return (
                    <tr key={permDef.code}>
                      <td
                        className={`px-4 py-3 font-mono text-[13px] ${
                          eff.granted
                            ? "text-on-surface"
                            : "text-on-surface-muted"
                        }`}
                      >
                        {permDef.code}
                      </td>
                      <td
                        className={`px-4 py-3 text-[13px] ${
                          eff.granted
                            ? "text-on-surface"
                            : "text-on-surface-muted"
                        }`}
                      >
                        {permDef.description}
                      </td>
                      <td className="px-4 py-3 whitespace-nowrap">
                        {eff.sourceType === "INHERITED" ? (
                          <span className="px-2.5 py-0.5 rounded bg-surface-subtle text-on-surface font-medium text-[11px] whitespace-nowrap">
                            Kế thừa ({eff.inheritedFrom})
                          </span>
                        ) : eff.sourceType === "DIRECT_GRANT" ? (
                          <span className="px-2.5 py-0.5 rounded bg-primary-container text-on-primary-container font-medium text-[11px] whitespace-nowrap">
                            Cấp trực tiếp
                          </span>
                        ) : eff.sourceType === "DIRECT_REVOKE" ? (
                          <span className="px-2.5 py-0.5 rounded bg-danger-container text-on-danger-container font-medium text-[11px] whitespace-nowrap">
                            Thu hồi trực tiếp
                          </span>
                        ) : (
                          <span className="text-[13px] text-on-surface-muted">
                            —
                          </span>
                        )}
                      </td>
                      <td className="px-4 py-3 whitespace-nowrap">
                        {eff.granted ? (
                          <span className="px-2.5 py-0.5 whitespace-nowrap rounded bg-success-container text-on-success-container font-semibold text-[11px]">
                            Đã cấp
                          </span>
                        ) : (
                          <span className="px-2.5 py-0.5 whitespace-nowrap rounded bg-surface-subtle text-on-surface-muted font-semibold text-[11px]">
                            Chưa cấp
                          </span>
                        )}
                      </td>
                      <td className="px-4 py-3 text-right whitespace-nowrap">
                        {eff.granted ? (
                          <button
                            type="button"
                            onClick={() => togglePermission(permDef.code, true)}
                            className="px-2.5 py-1 rounded border border-danger/30 text-danger hover:bg-danger-container font-medium text-[11px] whitespace-nowrap"
                          >
                            Thu hồi
                          </button>
                        ) : (
                          <button
                            type="button"
                            onClick={() =>
                              togglePermission(permDef.code, false)
                            }
                            className="px-2.5 py-1 rounded border border-primary text-primary hover:bg-primary-container/30 font-medium text-[11px] whitespace-nowrap"
                          >
                            Cấp quyền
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
      )}
    </div>
  );
}
