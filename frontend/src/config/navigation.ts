import {
  Archive,
  BarChart3,
  BellRing,
  Boxes,
  ClipboardCheck,
  Download,
  LayoutDashboard,
  Package,
  ReceiptText,
  ShieldCheck,
  Truck,
  UserCog,
  UserPlus,
} from 'lucide-react';
import { LucideIcon } from 'lucide-react';
import { PermissionCode, ScreenId } from '../types/wms';

export interface NavigationItem {
  label: string;
  screen: Exclude<ScreenId, 'login'>;
  activeScreens: ScreenId[];
  permission?: PermissionCode;
  icon: LucideIcon;
  badge?: 'new-alerts';
}

export interface NavigationGroup {
  title: string;
  items: NavigationItem[];
}

export const NAVIGATION_GROUPS: NavigationGroup[] = [
  {
    title: 'Tổng quan',
    items: [{ label: 'Tổng quan', screen: 'dashboard', activeScreens: ['dashboard'], icon: LayoutDashboard }],
  },
  {
    title: 'Quản lý kho',
    items: [
      { label: 'Chứng từ nhập / xuất', screen: 'stock-documents', activeScreens: ['stock-documents', 'stock-document-form', 'stock-document-detail'], permission: 'STOCK_DOCUMENT_WRITE', icon: ReceiptText },
      { label: 'Quản lý tồn kho', screen: 'inventory', activeScreens: ['inventory'], permission: 'INVENTORY_VIEW', icon: Package },
      { label: 'Kiểm kê kho', screen: 'stocktaking', activeScreens: ['stocktaking', 'stocktake-form'], permission: 'STOCKTAKE_WRITE', icon: ClipboardCheck },
    ],
  },
  {
    title: 'Danh mục',
    items: [
      { label: 'Sản phẩm', screen: 'products', activeScreens: ['products'], permission: 'PRODUCT_MANAGE', icon: Boxes },
      { label: 'Nhà cung cấp', screen: 'suppliers', activeScreens: ['suppliers'], permission: 'SUPPLIER_MANAGE', icon: Truck },
    ],
  },
  {
    title: 'Giám sát',
    items: [{ label: 'Cảnh báo tồn kho thấp', screen: 'low-stock-alerts', activeScreens: ['low-stock-alerts'], permission: 'ALERT_VIEW', icon: BellRing, badge: 'new-alerts' }],
  },
  {
    title: 'Thống kê và báo cáo',
    items: [
      { label: 'Thống kê nhập - xuất', screen: 'movement-statistics', activeScreens: ['movement-statistics'], permission: 'STATISTICS_VIEW', icon: BarChart3 },
      { label: 'Tồn kho cuối kỳ', screen: 'closing-stock', activeScreens: ['closing-stock'], permission: 'STATISTICS_VIEW', icon: Archive },
      { label: 'Xuất báo cáo', screen: 'report-export', activeScreens: ['report-export'], permission: 'REPORT_EXPORT', icon: Download },
    ],
  },
  {
    title: 'Quản trị hệ thống',
    items: [
      { label: 'Quản lý tài khoản', screen: 'user-accounts', activeScreens: ['user-accounts'], permission: 'ACCOUNT_ADMIN', icon: UserCog },
      { label: 'Tạo tài khoản mới', screen: 'account-create', activeScreens: ['account-create'], permission: 'ACCOUNT_ADMIN', icon: UserPlus },
      { label: 'Vai trò và quyền hạn', screen: 'account-detail', activeScreens: ['account-detail'], permission: 'ACCOUNT_ADMIN', icon: ShieldCheck },
    ],
  },
];

export const SCREEN_PERMISSION: Partial<Record<ScreenId, PermissionCode>> = Object.fromEntries(
  NAVIGATION_GROUPS.flatMap((group) => group.items.flatMap((item) =>
    item.permission
      ? item.activeScreens.map((screen) => [screen, item.permission] as const)
      : []
  ))
);

export function canAccessScreen(screen: ScreenId, can: (permission: PermissionCode) => boolean) {
  const requiredPermission = SCREEN_PERMISSION[screen];
  return !requiredPermission || can(requiredPermission);
}

export function getFirstAccessibleScreen(can: (permission: PermissionCode) => boolean): Exclude<ScreenId, 'login'> {
  return NAVIGATION_GROUPS.flatMap((group) => group.items)
    .find((item) => !item.permission || can(item.permission))?.screen ?? 'dashboard';
}
