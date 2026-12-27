import React, { useMemo, useState } from 'react';
import { Eye, EyeOff } from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { RoleCode } from '../types/wms';

const INITIAL_ROLES: { code: RoleCode; label: string }[] = [
  { code: 'WAREHOUSE_STAFF', label: 'Nhân viên kho' },
  { code: 'WAREHOUSE_MANAGER', label: 'Quản lý kho' },
  { code: 'ADMIN', label: 'Quản trị viên' },
];

export function CreateAccountScreen() {
  const { createAccount, navigate } = useWms();

  const [username, setUsername] = useState('');
  const [fullName, setFullName] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [role, setRole] = useState<RoleCode>('WAREHOUSE_STAFF');
  const [error, setError] = useState('');

  const passwordStrength = useMemo(() => {
    if (!password) {
      return { percent: 24, barClass: 'bg-amber-500' };
    }
    let score = 0;
    if (password.length >= 6) score += 1;
    if (password.length >= 10) score += 1;
    if (/[A-Z]/.test(password) && /[a-z]/.test(password)) score += 1;
    if (/\d/.test(password)) score += 1;
    if (/[^A-Za-z0-9]/.test(password)) score += 1;

    if (score <= 1) return { percent: 25, barClass: 'bg-amber-500' };
    if (score === 2) return { percent: 50, barClass: 'bg-amber-500' };
    if (score === 3) return { percent: 75, barClass: 'bg-primary' };
    return { percent: 100, barClass: 'bg-emerald-600' };
  }, [password]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');

    if (!username.trim() || !fullName.trim() || !password.trim()) {
      setError('Vui lòng nhập đầy đủ Tên đăng nhập, Họ và tên và Mật khẩu.');
      return;
    }

    if (/\s/.test(username.trim())) {
      setError('Tên đăng nhập không được chứa khoảng trắng.');
      return;
    }

    if (password.trim().length < 6) {
      setError('Mật khẩu khởi tạo phải có ít nhất 6 ký tự.');
      return;
    }

    let res;
    try {
      res = await createAccount({ username, fullName, password, email, phone, role });
    } catch {
      setError('Không thể tạo tài khoản trong trình duyệt này. Vui lòng thử lại.');
      return;
    }

    if (!res.ok) {
      setError(res.error ?? 'Không thể tạo tài khoản.');
      return;
    }

    navigate('user-accounts');
  };

  return (
    <div className="flex flex-col gap-6 max-w-3xl">
      <header className="flex flex-col gap-1">
        <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
          Tạo tài khoản mới
        </h1>
        <p className="text-[14px] text-on-surface-muted">
          Cấp tài khoản đăng nhập mới và gán vai trò ban đầu trong hệ thống.
        </p>
      </header>

      <section className="bg-surface-card border border-border rounded-md p-6">
        <form className="flex flex-col gap-5" onSubmit={handleSubmit} noValidate>
          {error && (
            <div
              role="alert"
              className="p-3 rounded bg-danger-container border border-danger/30 text-on-danger-container text-[13px] font-medium"
            >
              {error}
            </div>
          )}

          {/* Row 1: Username & Full Name */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
            <div className="flex flex-col gap-1.5">
              <label htmlFor="create-username" className="text-[12px] font-medium text-on-surface">
                Tên đăng nhập <span className="text-danger">*</span>
              </label>
              <input
                id="create-username"
                type="text"
                required
                value={username}
                onChange={(e) => {
                  setUsername(e.target.value);
                  setError('');
                }}
                placeholder="VD: minh.nv"
                className="px-3.5 py-2.5 rounded border border-border bg-surface-card text-[14px] text-on-surface placeholder:text-on-surface-muted focus:outline-none focus:border-primary focus:ring-2 focus:ring-primary/20"
              />
              <span className="text-[12px] text-on-surface-muted">
                Tên đăng nhập phải là duy nhất
              </span>
            </div>

            <div className="flex flex-col gap-1.5">
              <label htmlFor="create-fullname" className="text-[12px] font-medium text-on-surface">
                Họ và tên <span className="text-danger">*</span>
              </label>
              <input
                id="create-fullname"
                type="text"
                required
                value={fullName}
                onChange={(e) => {
                  setFullName(e.target.value);
                  setError('');
                }}
                placeholder="Nguyễn Văn Minh"
                className="px-3.5 py-2.5 rounded border border-border bg-surface-card text-[14px] text-on-surface placeholder:text-on-surface-muted focus:outline-none focus:border-primary focus:ring-2 focus:ring-primary/20"
              />
            </div>
          </div>

          {/* Row 2: Password */}
          <div className="flex flex-col gap-2">
            <label htmlFor="create-password" className="text-[12px] font-medium text-on-surface">
              Mật khẩu <span className="text-danger">*</span>
            </label>
            <div className="relative flex items-center">
              <input
                id="create-password"
                type={showPassword ? 'text' : 'password'}
                required
                value={password}
                onChange={(e) => {
                  setPassword(e.target.value);
                  setError('');
                }}
                placeholder="Nhập mật khẩu khởi tạo"
                className="w-full pl-3.5 pr-10 py-2.5 rounded border border-border bg-surface-card text-[14px] text-on-surface placeholder:text-on-surface-muted focus:outline-none focus:border-primary focus:ring-2 focus:ring-primary/20"
              />
              <button
                type="button"
                onClick={() => setShowPassword((v) => !v)}
                aria-label="Hiện hoặc ẩn mật khẩu"
                className="absolute right-2.5 p-1 rounded text-on-surface-muted hover:text-on-surface"
              >
                {showPassword ? (
                  <EyeOff className="w-[18px] h-[18px]" />
                ) : (
                  <Eye className="w-[18px] h-[18px]" />
                )}
              </button>
            </div>
            <div className="flex flex-col sm:flex-row sm:items-center gap-3 pt-0.5">
              <div className="flex-1 h-1.5 rounded-full bg-surface-subtle overflow-hidden">
                <div
                  className={`h-full rounded-full transition-all duration-200 ${passwordStrength.barClass}`}
                  style={{ width: `${passwordStrength.percent}%` }}
                />
              </div>
              <span className="text-[12px] text-on-surface-muted shrink-0">
                Gợi ý: nên kết hợp chữ hoa, chữ thường và số
              </span>
            </div>
          </div>

          {/* Row 3: Email & Phone */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
            <div className="flex flex-col gap-1.5">
              <label htmlFor="create-email" className="text-[12px] font-medium text-on-surface">
                Email
              </label>
              <input
                id="create-email"
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="minh.nv@smartwms.vn"
                className="px-3.5 py-2.5 rounded border border-border bg-surface-card text-[14px] text-on-surface placeholder:text-on-surface-muted focus:outline-none focus:border-primary focus:ring-2 focus:ring-primary/20"
              />
            </div>

            <div className="flex flex-col gap-1.5">
              <label htmlFor="create-phone" className="text-[12px] font-medium text-on-surface">
                Số điện thoại
              </label>
              <input
                id="create-phone"
                type="tel"
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                placeholder="09xx xxx xxx"
                className="px-3.5 py-2.5 rounded border border-border bg-surface-card text-[14px] text-on-surface placeholder:text-on-surface-muted focus:outline-none focus:border-primary focus:ring-2 focus:ring-primary/20"
              />
            </div>
          </div>

          <div className="border-t border-border" />

          {/* Row 4: Initial Role */}
          <div className="flex flex-col gap-2.5">
            <span className="text-[12px] font-medium text-on-surface">
              Vai trò ban đầu <span className="text-danger">*</span>
            </span>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
              {INITIAL_ROLES.map((item) => {
                const selected = role === item.code;
                return (
                  <label
                    key={item.code}
                    className={`px-4 py-3.5 rounded-md border flex items-start gap-3 cursor-pointer transition-colors ${
                      selected
                        ? 'border-primary bg-primary-container/15'
                        : 'border-border bg-surface-card hover:bg-surface'
                    }`}
                  >
                    <input
                      type="radio"
                      name="initial-role"
                      value={item.code}
                      checked={selected}
                      onChange={() => setRole(item.code)}
                      className="mt-0.5 w-4 h-4 text-primary border-border focus:ring-primary/30 shrink-0"
                    />
                    <span className="min-w-0">
                      <span className="block text-[13px] font-semibold text-on-surface leading-5">
                        {item.label}
                      </span>
                      <span className="block font-mono text-[11px] text-on-surface-muted mt-0.5">
                        {item.code}
                      </span>
                    </span>
                  </label>
                );
              })}
            </div>
          </div>

          <div className="border-t border-border" />

          {/* Footer Actions */}
          <footer className="flex items-center justify-end gap-3">
            <button
              type="button"
              onClick={() => navigate('user-accounts')}
              className="whitespace-nowrap px-4 py-2 rounded border border-border bg-surface-card text-on-surface hover:bg-surface-subtle font-medium text-[14px] transition-colors"
            >
              Hủy bỏ
            </button>
            <button
              type="submit"
              className="whitespace-nowrap px-4 py-2 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px] transition-colors"
            >
              Tạo tài khoản
            </button>
          </footer>
        </form>
      </section>
    </div>
  );
}
