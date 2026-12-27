import {
  LowStockAlert,
  PermissionCode,
  Product,
  RoleCode,
  StockDocument,
  StockLevel,
  StocktakeSlip,
  Supplier,
  UserAccount,
  InventoryTransaction,
} from '../types/wms';

export const ROLE_LABELS: Record<RoleCode, string> = {
  WAREHOUSE_MANAGER: 'Quản lý kho',
  WAREHOUSE_STAFF: 'Nhân viên kho',
  ADMIN: 'Quản trị viên',
};

export const ROLE_PERMISSIONS: Record<RoleCode, PermissionCode[]> = {
  WAREHOUSE_MANAGER: [
    'INVENTORY_VIEW',
    'PRODUCT_MANAGE',
    'SUPPLIER_MANAGE',
    'STOCK_DOCUMENT_WRITE',
    'STOCK_DOCUMENT_APPROVE',
    'STOCKTAKE_WRITE',
    'STOCKTAKE_APPROVE',
    'ALERT_VIEW',
    'ALERT_MANAGE',
    'STATISTICS_VIEW',
    'REPORT_EXPORT',
  ],
  WAREHOUSE_STAFF: [
    'INVENTORY_VIEW',
    'STOCK_DOCUMENT_WRITE',
    'STOCK_DOCUMENT_APPROVE',
    'STOCKTAKE_WRITE',
    'STOCKTAKE_APPROVE',
  ],
  ADMIN: ['ACCOUNT_ADMIN'],
};

export const ALL_PERMISSIONS: { code: PermissionCode; description: string }[] = [
  { code: 'STOCK_DOCUMENT_WRITE', description: 'Lập và gửi phiếu nhập / xuất kho' },
  { code: 'INVENTORY_VIEW', description: 'Tra cứu danh sách và chi tiết tồn kho' },
  { code: 'STOCKTAKE_WRITE', description: 'Tạo và cập nhật phiếu kiểm kê kho' },
  { code: 'PRODUCT_MANAGE', description: 'Thêm, sửa, ngừng sử dụng sản phẩm' },
  { code: 'SUPPLIER_MANAGE', description: 'Quản lý danh mục nhà cung cấp' },
  { code: 'ALERT_VIEW', description: 'Xem danh sách cảnh báo tồn kho thấp' },
  { code: 'ALERT_MANAGE', description: 'Cập nhật trạng thái và lưu trữ cảnh báo' },
  { code: 'STATISTICS_VIEW', description: 'Xem thống kê nhập - xuất và tồn kho cuối kỳ' },
  { code: 'REPORT_EXPORT', description: 'Xuất báo cáo theo định dạng được hỗ trợ' },
  { code: 'ACCOUNT_ADMIN', description: 'Quản lý tài khoản, vai trò và phân quyền' },
];

export function getEffectivePermissions(account: UserAccount): {
  code: PermissionCode;
  granted: boolean;
  sourceType: 'INHERITED' | 'DIRECT_GRANT' | 'DIRECT_REVOKE' | 'NONE';
  inheritedFrom?: RoleCode;
}[] {
  return ALL_PERMISSIONS.map((perm) => {
    const inheritedRole = account.roles.find((r) => ROLE_PERMISSIONS[r].includes(perm.code));
    if (account.directRevokes.includes(perm.code)) {
      return {
        code: perm.code,
        granted: false,
        sourceType: 'DIRECT_REVOKE',
        inheritedFrom: inheritedRole,
      };
    }
    if (account.directGrants.includes(perm.code)) {
      return {
        code: perm.code,
        granted: true,
        sourceType: 'DIRECT_GRANT',
      };
    }
    if (inheritedRole) {
      return {
        code: perm.code,
        granted: true,
        sourceType: 'INHERITED',
        inheritedFrom: inheritedRole,
      };
    }
    return {
      code: perm.code,
      granted: false,
      sourceType: 'NONE',
    };
  });
}

export function hasPermission(account: UserAccount | null, code: PermissionCode): boolean {
  if (!account) return false;
  if (account.directRevokes.includes(code)) return false;
  if (account.directGrants.includes(code)) return true;
  return account.roles.some((role) => ROLE_PERMISSIONS[role].includes(code));
}

export function getStockLevel(product: Product): StockLevel {
  if (product.quantityOnHand <= 0) return 'OUT_OF_STOCK';
  if (product.quantityOnHand < product.minThreshold) return 'LOW';
  return 'NORMAL';
}

export function formatVnNumber(value: number): string {
  return new Intl.NumberFormat('vi-VN').format(value);
}

export function getInitials(fullName: string): string {
  const parts = fullName.trim().split(/\s+/);
  if (parts.length === 0) return 'U';
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[parts.length - 2][0] + parts[parts.length - 1][0]).toUpperCase();
}

export const INITIAL_PRODUCTS: Product[] = [
  {
    id: 'p-1',
    code: 'SP-001',
    name: 'Thùng carton 5 lớp 60x40x40',
    category: 'Bao bì',
    unit: 'Cái',
    quantityOnHand: 1250,
    minThreshold: 300,
    status: 'ACTIVE',
    description: 'Thùng carton sóng BC chịu lực cao dùng cho đóng gói hàng xuất khẩu.',
    updatedAt: '03/12/2026 09:15',
  },
  {
    id: 'p-2',
    code: 'SP-002',
    name: 'Băng keo trong 48mm x 100y',
    category: 'Vật tư đóng gói',
    unit: 'Cuộn',
    quantityOnHand: 45,
    minThreshold: 100,
    status: 'ACTIVE',
    description: 'Băng keo OPP độ dính cao 50 mic, đóng thùng hàng tiêu chuẩn.',
    updatedAt: '03/12/2026 08:40',
  },
  {
    id: 'p-3',
    code: 'SP-003',
    name: 'Màng PE quấn pallet 50cm',
    category: 'Vật tư đóng gói',
    unit: 'Cuộn',
    quantityOnHand: 0,
    minThreshold: 50,
    status: 'ACTIVE',
    description: 'Màng chít PE 2.4kg lõi giấy mỏng quấn bảo vệ kiện pallet.',
    updatedAt: '02/12/2026 16:20',
  },
  {
    id: 'p-4',
    code: 'SP-004',
    name: 'Pallet nhựa 1200x1000x150mm',
    category: 'Thiết bị lưu trữ',
    unit: 'Cái',
    quantityOnHand: 320,
    minThreshold: 80,
    status: 'ACTIVE',
    description: 'Pallet nhựa HDPE tải trọng tĩnh 3000kg, 4 đường nâng.',
    updatedAt: '01/12/2026 14:05',
  },
  {
    id: 'p-5',
    code: 'SP-005',
    name: 'Tem nhãn mã vạch 100x150mm',
    category: 'Vật tư in ấn',
    unit: 'Cuộn',
    quantityOnHand: 18,
    minThreshold: 30,
    status: 'ACTIVE',
    description: 'Giấy decal cảm nhiệt trực tiếp 350 tem/cuộn.',
    updatedAt: '02/12/2026 11:30',
  },
  {
    id: 'p-6',
    code: 'SP-006',
    name: 'Túi chống sốc khí 30x40cm',
    category: 'Bao bì',
    unit: 'Cái',
    quantityOnHand: 4800,
    minThreshold: 1000,
    status: 'ACTIVE',
    description: 'Túi xốp nổ 2 lớp chống va đập linh kiện điện tử.',
    updatedAt: '03/12/2026 07:50',
  },
  {
    id: 'p-7',
    code: 'SP-007',
    name: 'Dây đai nhựa PP 15mm vàng',
    category: 'Vật tư đóng gói',
    unit: 'Cuộn',
    quantityOnHand: 16,
    minThreshold: 25,
    status: 'ACTIVE',
    description: 'Cuộn dây đai đóng kiện 10kg dùng cho máy đóng đai bán tự động.',
    updatedAt: '01/12/2026 15:10',
  },
  {
    id: 'p-8',
    code: 'SP-008',
    name: 'Khay nhựa công nghiệp B4',
    category: 'Thiết bị lưu trữ',
    unit: 'Cái',
    quantityOnHand: 640,
    minThreshold: 120,
    status: 'ACTIVE',
    description: 'Sóng nhựa bít 510x340x170mm phân loại linh kiện tại kệ.',
    updatedAt: '30/11/2026 17:00',
  },
  {
    id: 'p-9',
    code: 'SP-009',
    name: 'Hộp giấy kraft nắp gài 20x15x10',
    category: 'Bao bì',
    unit: 'Cái',
    quantityOnHand: 210,
    minThreshold: 200,
    status: 'INACTIVE',
    description: 'Mẫu hộp cũ đã thay thế bằng quy cách mới từ tháng 11/2026.',
    updatedAt: '15/11/2026 09:00',
  },
  {
    id: 'p-10',
    code: 'SP-010',
    name: 'Mực in ribbon Wax-Resin 110x300m',
    category: 'Vật tư in ấn',
    unit: 'Cuộn',
    quantityOnHand: 0,
    minThreshold: 20,
    status: 'ACTIVE',
    description: 'Cuộn ruy-băng mực in tem vận đơn chống trầy xước.',
    updatedAt: '03/12/2026 08:05',
  },
  {
    id: 'p-11',
    code: 'SP-011',
    name: 'Xốp chèn góc chữ L 50x50mm',
    category: 'Bao bì',
    unit: 'Cái',
    quantityOnHand: 2450,
    minThreshold: 500,
    status: 'ACTIVE',
    description: 'Thanh nẹp góc xốp PE foam dài 1m bảo vệ cạnh hàng hóa.',
    updatedAt: '02/12/2026 13:25',
  },
  {
    id: 'p-12',
    code: 'SP-012',
    name: 'Túi hút ẩm Silica Gel 50g',
    category: 'Vật tư đóng gói',
    unit: 'Gói',
    quantityOnHand: 0,
    minThreshold: 400,
    status: 'ACTIVE',
    description: 'Gói hạt chống ẩm tiêu chuẩn xuất khẩu cho thùng hàng điện tử.',
    updatedAt: '02/12/2026 17:45',
  },
];

export const INITIAL_SUPPLIERS: Supplier[] = [
  {
    id: 's-1',
    code: 'NCC-001',
    name: 'Công ty TNHH Bao Bì Đông Nam',
    contactName: 'Nguyễn Văn Hùng',
    phone: '0903 456 789',
    email: 'hung.nv@baobidongnam.vn',
    address: 'KCN Tân Bình, TP.HCM',
    status: 'ACTIVE',
  },
  {
    id: 's-2',
    code: 'NCC-002',
    name: 'Công ty CP Vật Tư Công Nghiệp Việt',
    contactName: 'Lê Thị Mai',
    phone: '0912 345 678',
    email: 'mai.le@vattuviet.vn',
    address: 'KCN Sóng Thần, Bình Dương',
    status: 'ACTIVE',
  },
  {
    id: 's-3',
    code: 'NCC-003',
    name: 'Công ty TNHH Nhựa Kỹ Thuật Á Châu',
    contactName: 'Phạm Hoàng Nam',
    phone: '0987 654 321',
    email: 'nam.ph@nhuaachau.vn',
    address: 'Quận 12, TP.HCM',
    status: 'INACTIVE',
  },
  {
    id: 's-4',
    code: 'NCC-004',
    name: 'Xí nghiệp Giấy Minh Phát',
    contactName: 'Đỗ Minh Quân',
    phone: '0938 112 233',
    email: 'quan@minhphat.vn',
    address: 'Biên Hòa, Đồng Nai',
    status: 'TERMINATED',
  },
];

export const INITIAL_STOCK_DOCUMENTS: StockDocument[] = [
  {
    id: 'doc-1',
    code: 'PN-2026-0142',
    type: 'IMPORT',
    supplierId: 's-1',
    date: '03/12/2026',
    isoDate: '2026-12-03',
    createdBy: 'Lê Hoàng Nam',
    status: 'PENDING_CHECK',
    note: 'Nhập bổ sung vật tư đóng gói đợt 1 tháng 12/2026.',
    lines: [
      { productId: 'p-1', quantity: 500 },
      { productId: 'p-2', quantity: 150 },
    ],
  },
  {
    id: 'doc-2',
    code: 'PX-2026-0090',
    type: 'EXPORT',
    date: '03/12/2026',
    isoDate: '2026-12-03',
    createdBy: 'Nguyễn Minh Tuấn',
    status: 'DRAFT',
    note: 'Xuất vật tư cho chuyền đóng gói khu B.',
    lines: [
      { productId: 'p-1', quantity: 120 },
      { productId: 'p-6', quantity: 400 },
    ],
  },
  {
    id: 'doc-3',
    code: 'PX-2026-0089',
    type: 'EXPORT',
    date: '03/12/2026',
    isoDate: '2026-12-03',
    createdBy: 'Nguyễn Minh Tuấn',
    status: 'COMPLETED',
    note: 'Xuất đơn hàng nội bộ kho trung chuyển.',
    lines: [
      { productId: 'p-1', quantity: 240 },
      { productId: 'p-6', quantity: 500 },
    ],
  },
  {
    id: 'doc-4',
    code: 'PN-2026-0141',
    type: 'IMPORT',
    supplierId: 's-2',
    date: '02/12/2026',
    isoDate: '2026-12-02',
    createdBy: 'Lê Hoàng Nam',
    status: 'COMPLETED',
    note: 'Nhập pallet và khay nhựa định kỳ.',
    lines: [
      { productId: 'p-4', quantity: 120 },
      { productId: 'p-8', quantity: 200 },
    ],
  },
  {
    id: 'doc-5',
    code: 'PN-2026-0140',
    type: 'IMPORT',
    supplierId: 's-1',
    date: '01/12/2026',
    isoDate: '2026-12-01',
    createdBy: 'Lê Hoàng Nam',
    status: 'CANCELLED',
    note: 'Hủy do nhà cung cấp giao sai quy cách kích thước.',
    lines: [{ productId: 'p-1', quantity: 300 }],
  },
];

export const INITIAL_STOCKTAKES: StocktakeSlip[] = [
  {
    id: 'st-1',
    code: 'KK-2026-0024',
    date: '03/12/2026',
    isoDate: '2026-12-03',
    createdBy: 'Nguyễn Minh Tuấn',
    note: 'Kiểm kê định kỳ đầu tháng 12/2026',
    status: 'DRAFT',
    items: [
      { productId: 'p-1', systemQty: 1250, actualQty: 1244, note: 'Hỏng do ẩm ướt 6 cái' },
      { productId: 'p-2', systemQty: 45, actualQty: 48, note: 'Chưa ghi nhận hoàn trả' },
      { productId: 'p-4', systemQty: 320, actualQty: 320, note: '' },
    ],
  },
  {
    id: 'st-2',
    code: 'KK-2026-0023',
    date: '30/11/2026',
    isoDate: '2026-11-30',
    createdBy: 'Lê Hoàng Nam',
    note: 'Chốt kiểm kê cuối tháng 11/2026',
    status: 'COMPLETED',
    items: [
      { productId: 'p-1', systemQty: 1180, actualQty: 1180, note: 'Khớp số liệu' },
      { productId: 'p-6', systemQty: 4300, actualQty: 4300, note: 'Khớp số liệu' },
      { productId: 'p-8', systemQty: 440, actualQty: 440, note: '' },
    ],
  },
  {
    id: 'st-3',
    code: 'KK-2026-0022',
    date: '15/11/2026',
    isoDate: '2026-11-15',
    createdBy: 'Lê Hoàng Nam',
    note: 'Kiểm kê đột xuất khu vực vật tư đóng gói (tạm hoãn)',
    status: 'CANCELLED',
    items: [
      { productId: 'p-2', systemQty: 90, actualQty: 90, note: '' },
      { productId: 'p-3', systemQty: 55, actualQty: 55, note: '' },
    ],
  },
];

export const INITIAL_ALERTS: LowStockAlert[] = [
  {
    id: 'al-1',
    productId: 'p-3',
    qtyAtAlert: 0,
    thresholdAtAlert: 50,
    status: 'NEW',
    createdAt: '03/12/2026 08:10',
    archived: false,
  },
  {
    id: 'al-2',
    productId: 'p-10',
    qtyAtAlert: 0,
    thresholdAtAlert: 20,
    status: 'NEW',
    createdAt: '03/12/2026 08:05',
    archived: false,
  },
  {
    id: 'al-3',
    productId: 'p-12',
    qtyAtAlert: 0,
    thresholdAtAlert: 400,
    status: 'NEW',
    createdAt: '02/12/2026 17:45',
    archived: false,
  },
  {
    id: 'al-4',
    productId: 'p-7',
    qtyAtAlert: 16,
    thresholdAtAlert: 25,
    status: 'NEW',
    createdAt: '02/12/2026 16:15',
    archived: false,
  },
  {
    id: 'al-5',
    productId: 'p-2',
    qtyAtAlert: 45,
    thresholdAtAlert: 100,
    status: 'READ',
    createdAt: '02/12/2026 15:40',
    archived: false,
  },
  {
    id: 'al-6',
    productId: 'p-5',
    qtyAtAlert: 18,
    thresholdAtAlert: 30,
    status: 'PROCESSING',
    createdAt: '01/12/2026 10:20',
    archived: false,
  },
  {
    id: 'al-7',
    productId: 'p-1',
    qtyAtAlert: 250,
    thresholdAtAlert: 300,
    status: 'RESOLVED',
    createdAt: '25/11/2026 09:00',
    archived: false,
  },
];

export const INITIAL_ACCOUNTS: UserAccount[] = [
  {
    id: 'u-1',
    username: 'tuan.nm',
    fullName: 'Nguyễn Minh Tuấn',
    email: 'tuan.nm@smartwms.vn',
    phone: '0901 234 567',
    roles: ['WAREHOUSE_MANAGER'],
    status: 'ACTIVE',
    directGrants: [],
    directRevokes: [],
  },
  {
    id: 'u-2',
    username: 'nam.lh',
    fullName: 'Lê Hoàng Nam',
    email: 'nam.lh@smartwms.vn',
    phone: '0902 345 678',
    roles: ['WAREHOUSE_STAFF'],
    status: 'ACTIVE',
    directGrants: ['ALERT_VIEW'],
    directRevokes: [],
  },
  {
    id: 'u-3',
    username: 'bao.tq',
    fullName: 'Trần Quốc Bảo',
    email: 'bao.tq@smartwms.vn',
    phone: '0909 888 777',
    roles: ['ADMIN'],
    status: 'ACTIVE',
    directGrants: [],
    directRevokes: [],
  },
  {
    id: 'u-4',
    username: 'huy.dv',
    fullName: 'Đặng Văn Huy',
    email: 'huy.dv@smartwms.vn',
    phone: '0918 222 333',
    roles: ['WAREHOUSE_STAFF'],
    status: 'DISABLED',
    directGrants: [],
    directRevokes: [],
  },
];

export const INITIAL_TRANSACTIONS: InventoryTransaction[] = [
  {
    id: 'tx-1',
    referenceCode: 'PX-2026-0089',
    sourceType: 'EXPORT',
    productId: 'p-1',
    quantityBefore: 1490,
    delta: -240,
    quantityAfter: 1250,
    isoDate: '2026-12-03',
    createdAt: '03/12/2026 09:15',
    actor: 'Nguyễn Minh Tuấn',
  },
  {
    id: 'tx-2',
    referenceCode: 'PX-2026-0089',
    sourceType: 'EXPORT',
    productId: 'p-6',
    quantityBefore: 5300,
    delta: -500,
    quantityAfter: 4800,
    isoDate: '2026-12-03',
    createdAt: '03/12/2026 09:15',
    actor: 'Nguyễn Minh Tuấn',
  },
  {
    id: 'tx-3',
    referenceCode: 'PN-2026-0141',
    sourceType: 'IMPORT',
    productId: 'p-4',
    quantityBefore: 200,
    delta: 120,
    quantityAfter: 320,
    isoDate: '2026-12-02',
    createdAt: '02/12/2026 14:20',
    actor: 'Nguyễn Minh Tuấn',
  },
];

export const SEVEN_DAY_MOVEMENTS = [
  { label: '27/11', isoDate: '2026-11-27', importQty: 840, exportQty: 540 },
  { label: '28/11', isoDate: '2026-11-28', importQty: 660, exportQty: 780 },
  { label: '29/11', isoDate: '2026-11-29', importQty: 1080, exportQty: 600 },
  { label: '30/11', isoDate: '2026-11-30', importQty: 360, exportQty: 480 },
  { label: '01/12', isoDate: '2026-12-01', importQty: 1020, exportQty: 900 },
  { label: '02/12', isoDate: '2026-12-02', importQty: 720, exportQty: 960 },
  { label: '03/12', isoDate: '2026-12-03', importQty: 1140, exportQty: 740 },
];

export const MONTHLY_MOVEMENT_BASELINE = [
  { key: '2026-07', label: '07/2026', importQty: 2800, exportQty: 2400 },
  { key: '2026-08', label: '08/2026', importQty: 3450, exportQty: 2890 },
  { key: '2026-09', label: '09/2026', importQty: 3120, exportQty: 3210 },
  { key: '2026-10', label: '10/2026', importQty: 3780, exportQty: 2980 },
  { key: '2026-11', label: '11/2026', importQty: 4130, exportQty: 2970 },
  { key: '2026-12', label: '12/2026 (đến 03/12)', importQty: 1140, exportQty: 740 },
];
