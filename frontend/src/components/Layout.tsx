import React, { useMemo, useState } from 'react';
import {
  ArrowLeft,
  Bell,
  CheckCircle2,
  LogOut,
  Menu,
  Search,
  ShieldCheck,
  Warehouse,
  X,
} from 'lucide-react';
import { useWms } from '../context/WmsContext';
import { ROLE_LABELS, getInitials } from '../data/seedData';
import { ScreenId } from '../types/wms';
import { NAVIGATION_GROUPS } from '../config/navigation';

interface BreadcrumbItem {
  label: string;
  screen?: ScreenId;
}

const SCREEN_BREADCRUMBS: Record<ScreenId, BreadcrumbItem[]> = {
  login: [{ label: 'Đăng nhập' }],
  dashboard: [{ label: 'Hệ thống kho' }, { label: 'Tổng quan' }],
  inventory: [{ label: 'Quản lý kho', screen: 'dashboard' }, { label: 'Quản lý tồn kho' }],
  products: [{ label: 'Danh mục', screen: 'dashboard' }, { label: 'Sản phẩm' }],
  suppliers: [{ label: 'Danh mục', screen: 'dashboard' }, { label: 'Nhà cung cấp' }],
  'stock-documents': [{ label: 'Quản lý kho', screen: 'dashboard' }, { label: 'Chứng từ nhập / xuất' }],
  'stock-document-form': [
    { label: 'Chứng từ nhập / xuất', screen: 'stock-documents' },
    { label: 'Lập / Sửa phiếu' },
  ],
  'stock-document-detail': [
    { label: 'Chứng từ nhập / xuất', screen: 'stock-documents' },
    { label: 'Chi tiết chứng từ' },
  ],
  stocktaking: [{ label: 'Quản lý kho', screen: 'dashboard' }, { label: 'Kiểm kê kho' }],
  'stocktake-form': [
    { label: 'Kiểm kê kho', screen: 'stocktaking' },
    { label: 'Lập phiếu kiểm kê' },
  ],
  'low-stock-alerts': [{ label: 'Giám sát', screen: 'dashboard' }, { label: 'Cảnh báo tồn kho thấp' }],
  'movement-statistics': [{ label: 'Thống kê và báo cáo', screen: 'dashboard' }, { label: 'Thống kê nhập - xuất' }],
  'closing-stock': [{ label: 'Thống kê và báo cáo', screen: 'dashboard' }, { label: 'Tồn kho cuối kỳ' }],
  'report-export': [{ label: 'Thống kê và báo cáo', screen: 'dashboard' }, { label: 'Xuất báo cáo' }],
  'user-accounts': [{ label: 'Quản trị hệ thống' }, { label: 'Quản lý tài khoản' }],
  'account-create': [
    { label: 'Quản lý tài khoản', screen: 'user-accounts' },
    { label: 'Tạo tài khoản mới' },
  ],
  'account-detail': [
    { label: 'Quản lý tài khoản', screen: 'user-accounts' },
    { label: 'Chi tiết & Phân quyền' },
  ],
};

export function Layout({ children }: { children: React.ReactNode }) {
  const {
    currentUser,
    activeScreen,
    screenParams,
    accounts,
    navigate,
    logout,
    alerts,
    products,
    stockDocuments,
    can,
    toast,
    dismissToast,
  } = useWms();

  const [sidebarOpen, setSidebarOpen] = useState(true);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [quickQuery, setQuickQuery] = useState('');
  const [searchOpen, setSearchOpen] = useState(false);

  const isAdminPortal = can('ACCOUNT_ADMIN') && (
    activeScreen === 'user-accounts' ||
    activeScreen === 'account-create' ||
    activeScreen === 'account-detail'
  );
  const newAlertsCount = alerts.filter((a) => a.status === 'NEW' && !a.archived).length;

  const quickResults = useMemo(() => {
    const q = quickQuery.trim().toLowerCase();
    if (!q) return { products: [], docs: [] };
    return {
      products: can('INVENTORY_VIEW') ? products
        .filter((p) => p.code.toLowerCase().includes(q) || p.name.toLowerCase().includes(q))
        .slice(0, 4) : [],
      docs: can('STOCK_DOCUMENT_WRITE') ? stockDocuments
        .filter((d) => d.code.toLowerCase().includes(q))
        .slice(0, 4) : [],
    };
  }, [quickQuery, products, stockDocuments, can]);

  const navItemClass = (screens: ScreenId[]) => {
    const active = screens.includes(activeScreen);
    return `flex items-center gap-3 px-3 py-2 rounded font-medium text-[14px] leading-5 transition-colors whitespace-nowrap ${
      active
        ? 'bg-sidebar-active text-on-sidebar'
        : 'text-sidebar-muted hover:bg-sidebar-active/60 hover:text-on-sidebar'
    }`;
  };

  const handleNavClick = (screen: ScreenId) => {
    navigate(screen);
    setMobileOpen(false);
  };

  const renderSidebarContent = () => (
    <div className="flex flex-col justify-between h-full">
      <div className="flex flex-col">
        <div className="h-16 px-5 flex items-center gap-3 border-b border-sidebar-active shrink-0">
          <div className="w-8 h-8 rounded bg-primary flex items-center justify-center text-on-primary shrink-0">
            {isAdminPortal ? <ShieldCheck className="w-5 h-5" /> : <Warehouse className="w-5 h-5" />}
          </div>
          <div className="min-w-0">
            <p className="font-semibold text-[14px] text-on-sidebar truncate">Smart Warehouse</p>
            <p className="text-[11px] font-medium text-sidebar-muted truncate">
              {isAdminPortal ? 'Cổng Quản trị viên' : 'Quản lý kho nội bộ'}
            </p>
          </div>
        </div>

        <nav className="p-3 flex flex-col gap-5 overflow-y-auto" aria-label="Điều hướng chính">
          {NAVIGATION_GROUPS.map((group) => {
            const visibleItems = group.items.filter((item) => !item.permission || can(item.permission));
            if (visibleItems.length === 0) return null;
            return (
              <div key={group.title} className="flex flex-col gap-1">
                <span className="px-3 py-1 text-[11px] font-semibold text-sidebar-muted tracking-wider uppercase">
                  {group.title}
                </span>
                {visibleItems.map((item) => {
                  const Icon = item.icon;
                  return (
                    <button
                      key={item.screen}
                      type="button"
                      onClick={() => handleNavClick(item.screen)}
                      className={item.badge ? `flex items-center justify-between px-3 py-2 rounded font-medium text-[14px] leading-5 transition-colors whitespace-nowrap ${item.activeScreens.includes(activeScreen) ? 'bg-sidebar-active text-on-sidebar' : 'text-sidebar-muted hover:bg-sidebar-active/60 hover:text-on-sidebar'}` : navItemClass(item.activeScreens)}
                    >
                      <span className="flex items-center gap-3">
                        <Icon className="w-5 h-5 shrink-0" />
                        <span>{item.label}</span>
                      </span>
                      {item.badge === 'new-alerts' && newAlertsCount > 0 && (
                        <span className="px-1.5 py-0.5 rounded bg-danger text-on-danger text-[11px] font-semibold tabular-nums">
                          {newAlertsCount}
                        </span>
                      )}
                    </button>
                  );
                })}
              </div>
            );
          })}
        </nav>
      </div>
    </div>
  );

  const selectedDetailAccount =
    activeScreen === 'account-detail'
      ? accounts.find((a) => a.id === screenParams.accountId) ??
        accounts.find((a) => a.username === 'nam.lh') ??
        accounts[0]
      : null;

  const breadcrumbs: BreadcrumbItem[] =
    activeScreen === 'account-detail' && selectedDetailAccount
      ? [
          { label: 'Quản lý tài khoản', screen: 'user-accounts' },
          { label: selectedDetailAccount.username },
        ]
      : SCREEN_BREADCRUMBS[activeScreen] ?? [];
  const primaryRoleLabel = currentUser?.roles[0] ? ROLE_LABELS[currentUser.roles[0]] : 'Người dùng';

  return (
    <div className="min-h-screen flex bg-surface text-on-surface">
      {/* Desktop Sidebar */}
      {sidebarOpen && (
        <aside className="w-[250px] shrink-0 bg-sidebar text-on-sidebar min-h-screen hidden lg:flex flex-col border-r border-sidebar-active sticky top-0 h-screen">
          {renderSidebarContent()}
        </aside>
      )}

      {/* Mobile Drawer Sidebar */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div className="fixed inset-0 bg-on-surface/40" onClick={() => setMobileOpen(false)} />
          <aside className="relative w-[250px] max-w-[85vw] bg-sidebar text-on-sidebar h-full flex flex-col border-r border-sidebar-active z-10">
            {renderSidebarContent()}
          </aside>
        </div>
      )}

      {/* Main Column */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Topbar */}
        <header className="h-16 bg-surface-card border-b border-border px-4 lg:px-6 flex items-center justify-between gap-4 sticky top-0 z-20">
          <div className="flex items-center gap-3 min-w-0">
            {activeScreen === 'account-create' || activeScreen === 'account-detail' ? (
              <button
                type="button"
                onClick={() => navigate('user-accounts')}
                aria-label="Quay lại Quản lý tài khoản"
                className="p-2 rounded text-on-surface-muted hover:bg-surface-subtle hover:text-on-surface shrink-0"
              >
                <ArrowLeft className="w-4 h-4" />
              </button>
            ) : (
              <button
                type="button"
                onClick={() => {
                  if (window.innerWidth < 1024) setMobileOpen((v) => !v);
                  else setSidebarOpen((v) => !v);
                }}
                aria-label="Thu gọn hoặc mở thanh điều hướng"
                className="p-2 rounded text-on-surface-muted hover:bg-surface-subtle hover:text-on-surface shrink-0"
              >
                <Menu className="w-5 h-5" />
              </button>
            )}
            <nav aria-label="Breadcrumb" className="flex items-center gap-2 text-[13px] truncate">
              {breadcrumbs.map((b, i) => (
                <React.Fragment key={b.label}>
                  {i > 0 && <span className="text-on-surface-muted">/</span>}
                  {b.screen ? (
                    <button
                      type="button"
                      onClick={() => navigate(b.screen!)}
                      className="text-on-surface-muted hover:text-primary transition-colors whitespace-nowrap"
                    >
                      {b.label}
                    </button>
                  ) : (
                    <span className="font-medium text-on-surface whitespace-nowrap">{b.label}</span>
                  )}
                </React.Fragment>
              ))}
            </nav>
          </div>

          <div className="flex items-center gap-3 sm:gap-4 shrink-0">
            {/* Quick Search */}
            {(can('INVENTORY_VIEW') || can('STOCK_DOCUMENT_WRITE')) && (
              <div className="hidden md:block relative">
                <div className="flex items-center relative">
                  <Search className="w-4 h-4 text-on-surface-muted absolute left-3 pointer-events-none" />
                  <input
                    type="search"
                    value={quickQuery}
                    onChange={(e) => {
                      setQuickQuery(e.target.value);
                      setSearchOpen(true);
                    }}
                    onFocus={() => setSearchOpen(true)}
                    onBlur={() => setTimeout(() => setSearchOpen(false), 180)}
                    placeholder="Tra cứu nhanh mã SP, chứng từ..."
                    className="w-64 pl-9 pr-3 py-1.5 rounded border border-border bg-surface text-[13px] focus:outline-none focus:border-primary focus:ring-2 focus:ring-primary/20"
                  />
                </div>

                {searchOpen && quickQuery.trim() && (
                  <div className="absolute right-0 mt-1.5 w-80 bg-surface-card border border-border rounded-md shadow-lg z-40 overflow-hidden">
                    {quickResults.products.length === 0 && quickResults.docs.length === 0 ? (
                      <div className="p-3 text-[13px] text-on-surface-muted">
                        Không tìm thấy kết quả cho "{quickQuery}"
                      </div>
                    ) : (
                      <div className="divide-y divide-border">
                        {quickResults.products.length > 0 && (
                          <div className="p-2">
                            <div className="px-2 py-1 text-[11px] font-semibold text-on-surface-muted uppercase">
                              Sản phẩm
                            </div>
                            {quickResults.products.map((p) => (
                              <button
                                key={p.id}
                                type="button"
                                onMouseDown={() => {
                                  navigate('inventory', { searchQuery: p.code });
                                  setQuickQuery('');
                                }}
                                className="w-full text-left px-2 py-1.5 rounded hover:bg-surface-subtle flex items-center justify-between gap-2 text-[13px]"
                              >
                                <span className="truncate font-medium text-on-surface">{p.name}</span>
                                <span className="font-mono text-[12px] text-primary shrink-0">{p.code}</span>
                              </button>
                            ))}
                          </div>
                        )}
                        {quickResults.docs.length > 0 && (
                          <div className="p-2">
                            <div className="px-2 py-1 text-[11px] font-semibold text-on-surface-muted uppercase">
                              Chứng từ
                            </div>
                            {quickResults.docs.map((d) => (
                              <button
                                key={d.id}
                                type="button"
                                onMouseDown={() => {
                                  navigate('stock-document-detail', { docId: d.id });
                                  setQuickQuery('');
                                }}
                                className="w-full text-left px-2 py-1.5 rounded hover:bg-surface-subtle flex items-center justify-between gap-2 text-[13px]"
                              >
                                <span className="font-mono font-medium text-primary">{d.code}</span>
                                <span className="text-[12px] text-on-surface-muted">{d.date}</span>
                              </button>
                            ))}
                          </div>
                        )}
                      </div>
                    )}
                  </div>
                )}
              </div>
            )}

            {/* Alerts Shortcut */}
            {can('ALERT_VIEW') && (
              <button
                type="button"
                onClick={() => navigate('low-stock-alerts')}
                aria-label="Cảnh báo tồn kho"
                className="relative p-2 rounded text-on-surface-muted hover:bg-surface-subtle hover:text-on-surface"
              >
                <Bell className="w-5 h-5" />
                {newAlertsCount > 0 && (
                  <span className="absolute top-1.5 right-1.5 w-2 h-2 rounded-full bg-danger" />
                )}
              </button>
            )}

            {/* User Profile & Logout */}
            <div className="flex items-center gap-3 pl-3 border-l border-border">
              <div
                className="w-8 h-8 rounded-full bg-primary-container text-on-primary-container flex items-center justify-center text-[12px] font-semibold shrink-0"
              >
                {currentUser ? getInitials(currentUser.fullName) : 'U'}
              </div>
              <div className="hidden sm:flex flex-col">
                <span className="text-[12px] font-medium text-on-surface leading-4">
                  {currentUser?.fullName ?? 'Nguyễn Minh Tuấn'}
                </span>
                <span className="text-[11px] font-medium text-on-surface-muted leading-4">
                  {primaryRoleLabel}
                </span>
              </div>
              <button
                type="button"
                onClick={logout}
                title="Đăng xuất"
                aria-label="Đăng xuất"
                className="p-1.5 rounded text-on-surface-muted hover:bg-danger-container hover:text-danger transition-colors"
              >
                <LogOut className="w-[18px] h-[18px]" />
              </button>
            </div>
          </div>
        </header>

        {/* Main Content */}
        <main className="p-4 sm:p-6 flex flex-col gap-6 flex-1">{children}</main>
      </div>

      {/* Global Toast */}
      {toast && (
        <div
          role="status"
          className={`fixed bottom-5 right-5 z-50 max-w-md rounded-md px-4 py-3 shadow-lg border flex items-center gap-3 ${
            toast.type === 'error'
              ? 'bg-danger-container border-danger/30 text-on-danger-container'
              : toast.type === 'info'
              ? 'bg-info-container border-info/30 text-on-info-container'
              : 'bg-success-container border-success/30 text-on-success-container'
          }`}
        >
          <CheckCircle2 className="w-5 h-5 shrink-0" />
          <span className="text-[13px] font-medium">{toast.message}</span>
          <button
            type="button"
            onClick={dismissToast}
            aria-label="Đóng thông báo"
            className="p-0.5 rounded hover:bg-black/5"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
      )}
    </div>
  );
}
