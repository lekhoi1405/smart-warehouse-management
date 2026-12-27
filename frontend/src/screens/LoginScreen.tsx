import React, { useState } from 'react';
import {
  AlertCircle,
  Eye,
  EyeOff,
  Loader2,
  Lock,
  User,
  Warehouse,
} from 'lucide-react';
import { useWms } from '../context/WmsContext';

type DemoRole = 'WAREHOUSE_MANAGER' | 'WAREHOUSE_STAFF' | 'ADMIN';

// Tài khoản demo đọc từ biến môi trường (SourceCode/.env.local) – không hardcode mật khẩu trong mã nguồn.
const DEMO_ACCOUNTS: Record<DemoRole, { username: string; password: string }> = {
  WAREHOUSE_MANAGER: {
    username: import.meta.env.VITE_DEMO_MANAGER_USERNAME ?? '',
    password: import.meta.env.VITE_DEMO_MANAGER_PASSWORD ?? '',
  },
  WAREHOUSE_STAFF: {
    username: import.meta.env.VITE_DEMO_STAFF_USERNAME ?? '',
    password: import.meta.env.VITE_DEMO_STAFF_PASSWORD ?? '',
  },
  ADMIN: {
    username: import.meta.env.VITE_DEMO_ADMIN_USERNAME ?? '',
    password: import.meta.env.VITE_DEMO_ADMIN_PASSWORD ?? '',
  },
};

const DEMO_ROLES: { role: DemoRole; label: string }[] = [
  { role: 'WAREHOUSE_MANAGER', label: 'Quản lý kho' },
  { role: 'WAREHOUSE_STAFF', label: 'Nhân viên kho' },
  { role: 'ADMIN', label: 'Quản trị viên' },
];

export function LoginScreen() {
  const { loginWithCredentials } = useWms();

  const [username, setUsername] = useState(() => {
    try {
      return localStorage.getItem('smart_wms_remembered_username') ?? '';
    } catch {
      return '';
    }
  });
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [rememberMe, setRememberMe] = useState(true);
  const [userError, setUserError] = useState(false);
  const [passError, setPassError] = useState(false);
  const [alertInfo, setAlertInfo] = useState<{ title: string; message: string } | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const [imgFailed, setImgFailed] = useState(false);

  const fillDemoAccount = (role: DemoRole, label: string) => {
    const account = DEMO_ACCOUNTS[role];
    setUserError(false);
    setPassError(false);
    if (!account.username || !account.password) {
      setAlertInfo({
        title: 'Chưa cấu hình tài khoản demo',
        message: `Chưa có tài khoản demo cho vai trò ${label}. Khai báo VITE_DEMO_* trong file .env.local của frontend.`,
      });
      return;
    }
    setAlertInfo(null);
    setUsername(account.username);
    setPassword(account.password);
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setAlertInfo(null);
    const uEmpty = !username.trim();
    const pEmpty = !password.trim();
    setUserError(uEmpty);
    setPassError(pEmpty);
    if (uEmpty || pEmpty) {
      return;
    }

    setIsLoading(true);
    setTimeout(async () => {
      let res;
      try {
        res = await loginWithCredentials(username, password);
      } catch {
        setIsLoading(false);
        setAlertInfo({
          title: 'Không thể xác thực',
          message: 'Trình duyệt không hỗ trợ xác thực an toàn. Vui lòng cập nhật trình duyệt và thử lại.',
        });
        return;
      }
      setIsLoading(false);
      if (res.ok) {
        try {
          if (rememberMe) localStorage.setItem('smart_wms_remembered_username', username.trim());
          else localStorage.removeItem('smart_wms_remembered_username');
        } catch {
          // Remembering the username is optional when browser storage is unavailable.
        }
      }
      if (!res.ok) {
        if (res.reason === 'DISABLED') {
          setAlertInfo({
            title: 'Tài khoản đã bị vô hiệu hóa',
            message:
              'Tài khoản này hiện đang ở trạng thái DISABLED. Vui lòng liên hệ Quản trị viên hệ thống.',
          });
        } else {
          setAlertInfo({
            title: 'Thông tin đăng nhập không chính xác',
            message: 'Tên đăng nhập hoặc mật khẩu không đúng. Vui lòng kiểm tra lại.',
          });
        }
      }
    }, 350);
  };

  return (
    <div className="min-h-screen grid grid-cols-1 lg:grid-cols-12">
      {/* Left Visual Section */}
      <section className="lg:col-span-6 bg-sidebar text-on-sidebar p-8 lg:p-12 flex flex-col justify-between">
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded bg-primary flex items-center justify-center text-on-primary shrink-0">
            <Warehouse className="w-6 h-6" />
          </div>
          <div>
            <p className="font-semibold text-[16px] leading-6 text-on-sidebar">Smart Warehouse</p>
            <p className="text-[12px] font-medium text-sidebar-muted">Hệ thống quản lý kho nội bộ</p>
          </div>
        </div>

        <div className="my-8 flex flex-col items-center gap-6">
          {!imgFailed ? (
            <img
              src="/src/assets/images/login_warehouse_visual_1796286556603.jpg"
              alt="Minh họa vận hành kho hàng thông minh"
              referrerPolicy="no-referrer"
              onError={() => setImgFailed(true)}
              className="w-full max-w-lg aspect-video rounded-md border border-sidebar-active object-cover"
            />
          ) : (
            <div className="w-full max-w-lg aspect-video rounded-md border border-sidebar-active bg-sidebar-active/40 flex flex-col items-center justify-center gap-3 p-6 text-center">
              <Warehouse className="w-12 h-12 text-primary" />
              <span className="text-[14px] font-medium text-on-sidebar">
                Smart Warehouse Operations Center
              </span>
            </div>
          )}

          <div className="max-w-lg text-center lg:text-left">
            <h2 className="font-bold text-[24px] leading-8 tracking-tight text-on-sidebar mb-2 text-balance">
              Kiểm soát tồn kho chính xác, vận hành minh bạch
            </h2>
            <p className="text-[14px] leading-5 text-sidebar-muted text-pretty">
              Quản lý tập trung chứng từ nhập xuất, kiểm kê định kỳ, cảnh báo tồn kho thấp và phân
              quyền truy cập theo vai trò nghiệp vụ.
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-4 pt-6 border-t border-sidebar-active text-[13px] text-sidebar-muted">
          <span>Phiên bản doanh nghiệp • Single-Warehouse WMS</span>
          <span>Bảo mật &amp; Phân quyền RBAC</span>
        </div>
      </section>

      {/* Right Login Form Section */}
      <main className="lg:col-span-6 bg-surface-card p-8 lg:p-16 flex flex-col justify-center items-center">
        <div className="w-full max-w-md flex flex-col gap-6">
          <header className="flex flex-col gap-1.5">
            <h1 className="font-bold text-[24px] leading-8 tracking-tight text-on-surface">
              Đăng nhập hệ thống
            </h1>
            <p className="text-[14px] text-on-surface-muted">
              Chào mừng bạn đến với Smart Warehouse Management
            </p>
          </header>

          {alertInfo && (
            <div
              role="alert"
              className="rounded p-3.5 bg-danger-container border border-danger/30 text-on-danger-container flex items-start gap-2.5"
            >
              <AlertCircle className="w-5 h-5 shrink-0 mt-0.5" />
              <div className="flex flex-col gap-0.5">
                <span className="text-[14px] font-semibold">{alertInfo.title}</span>
                <span className="text-[13px]">{alertInfo.message}</span>
              </div>
            </div>
          )}

          <form onSubmit={handleSubmit} className="flex flex-col gap-5" noValidate>
            <label className="flex flex-col gap-1.5">
              <span className="text-[12px] font-medium text-on-surface">
                Tên đăng nhập <span className="text-danger">*</span>
              </span>
              <div className="relative flex items-center">
                <User className="w-[18px] h-[18px] text-on-surface-muted absolute left-3 pointer-events-none" />
                <input
                  type="text"
                  value={username}
                  onChange={(e) => {
                    setUsername(e.target.value);
                    setUserError(false);
                  }}
                  placeholder="Nhập tên đăng nhập"
                  autoComplete="username"
                  className={`w-full pl-9 pr-3.5 py-2.5 rounded border bg-surface-card text-[14px] text-on-surface placeholder:text-on-surface-muted focus:outline-none focus:ring-2 ${
                    userError
                      ? 'border-danger focus:border-danger focus:ring-danger/20'
                      : 'border-border focus:border-primary focus:ring-primary/20'
                  }`}
                />
              </div>
              {userError && (
                <span className="text-[13px] text-danger" role="alert">
                  Vui lòng nhập tên đăng nhập
                </span>
              )}
            </label>

            <div className="flex flex-col gap-1.5">
              <label htmlFor="login-password" className="text-[12px] font-medium text-on-surface">
                Mật khẩu <span className="text-danger">*</span>
              </label>
              <div className="relative flex items-center">
                <Lock className="w-[18px] h-[18px] text-on-surface-muted absolute left-3 pointer-events-none" />
                <input
                  id="login-password"
                  type={showPassword ? 'text' : 'password'}
                  value={password}
                  onChange={(e) => {
                    setPassword(e.target.value);
                    setPassError(false);
                  }}
                  placeholder="Nhập mật khẩu"
                  autoComplete="current-password"
                  className={`w-full pl-9 pr-10 py-2.5 rounded border bg-surface-card text-[14px] text-on-surface placeholder:text-on-surface-muted focus:outline-none focus:ring-2 ${
                    passError
                      ? 'border-danger focus:border-danger focus:ring-danger/20'
                      : 'border-border focus:border-primary focus:ring-primary/20'
                  }`}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((v) => !v)}
                  aria-label="Hiện hoặc ẩn mật khẩu"
                  className="absolute right-2.5 text-on-surface-muted hover:text-on-surface p-1 rounded"
                >
                  {showPassword ? <EyeOff className="w-[18px] h-[18px]" /> : <Eye className="w-[18px] h-[18px]" />}
                </button>
              </div>
              {passError && (
                <span className="text-[13px] text-danger" role="alert">
                  Vui lòng nhập mật khẩu
                </span>
              )}
            </div>

            <div className="flex items-center justify-between">
              <label className="inline-flex items-center gap-2 cursor-pointer">
                <input
                  type="checkbox"
                  checked={rememberMe}
                  onChange={(e) => setRememberMe(e.target.checked)}
                  className="w-4 h-4 rounded border-border text-primary focus:ring-primary/30"
                />
                <span className="text-[13px] text-on-surface">
                  Ghi nhớ tên đăng nhập trên thiết bị này
                </span>
              </label>
            </div>

            <button
              type="submit"
              disabled={isLoading}
              className="whitespace-nowrap w-full inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded bg-primary text-on-primary hover:bg-primary-hover font-medium text-[14px] transition-colors disabled:opacity-60 disabled:cursor-not-allowed"
            >
              {isLoading && <Loader2 className="w-[18px] h-[18px] animate-spin" />}
              <span>{isLoading ? 'Đang xác thực...' : 'Đăng nhập'}</span>
            </button>
          </form>

          {/* Quick Role Demo Links */}
          <div className="pt-5 border-t border-border flex flex-col gap-2.5">
            <span className="text-[12px] font-medium text-on-surface-muted">
              Truy cập nhanh theo vai trò (bấm để điền tài khoản demo):
            </span>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
              {DEMO_ROLES.map(({ role, label }) => (
                <button
                  key={role}
                  type="button"
                  onClick={() => fillDemoAccount(role, label)}
                  title={DEMO_ACCOUNTS[role].username ? `Điền tài khoản ${DEMO_ACCOUNTS[role].username}` : 'Chưa cấu hình tài khoản demo'}
                  className={`px-3 py-2 rounded border bg-surface hover:border-primary text-center transition-colors ${
                    username && username === DEMO_ACCOUNTS[role].username ? 'border-primary' : 'border-border'
                  }`}
                >
                  <span className="text-[12px] font-medium text-on-surface block">{label}</span>
                  <span className="text-[10px] font-mono font-semibold text-on-surface-muted">{role}</span>
                </button>
              ))}
            </div>
          </div>
        </div>
      </main>
    </div>
  );
}
