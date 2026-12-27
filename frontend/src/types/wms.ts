export type ScreenId =
  | 'login'
  | 'dashboard'
  | 'inventory'
  | 'products'
  | 'suppliers'
  | 'stock-documents'
  | 'stock-document-form'
  | 'stock-document-detail'
  | 'stocktaking'
  | 'stocktake-form'
  | 'low-stock-alerts'
  | 'movement-statistics'
  | 'closing-stock'
  | 'report-export'
  | 'user-accounts'
  | 'account-create'
  | 'account-detail';

export type RoleCode = 'WAREHOUSE_MANAGER' | 'WAREHOUSE_STAFF' | 'ADMIN';

export type PermissionCode =
  | 'INVENTORY_VIEW'
  | 'PRODUCT_MANAGE'
  | 'SUPPLIER_MANAGE'
  | 'STOCK_DOCUMENT_WRITE'
  | 'STOCK_DOCUMENT_APPROVE'
  | 'STOCKTAKE_WRITE'
  | 'STOCKTAKE_APPROVE'
  | 'ALERT_VIEW'
  | 'ALERT_MANAGE'
  | 'STATISTICS_VIEW'
  | 'REPORT_EXPORT'
  | 'ACCOUNT_ADMIN';

export type ProductStatus = 'ACTIVE' | 'INACTIVE';
export type StockLevel = 'NORMAL' | 'LOW' | 'OUT_OF_STOCK';

export interface Product {
  id: string;
  code: string;
  name: string;
  category: string;
  unit: string;
  quantityOnHand: number;
  minThreshold: number;
  status: ProductStatus;
  description?: string;
  updatedAt: string;
}

export type SupplierStatus = 'ACTIVE' | 'INACTIVE' | 'TERMINATED';

export interface Supplier {
  id: string;
  code: string;
  name: string;
  contactName: string;
  phone: string;
  email: string;
  address: string;
  status: SupplierStatus;
}

export type StockDocumentType = 'IMPORT' | 'EXPORT';
export type StockDocumentStatus =
  | 'DRAFT'
  | 'PENDING_CHECK'
  | 'RECORDED'
  | 'COMPLETED'
  | 'CANCELLED';

export interface StockDocumentLine {
  productId: string;
  quantity: number;
}

export interface StockDocument {
  id: string;
  code: string;
  type: StockDocumentType;
  supplierId?: string;
  date: string; // DD/MM/YYYY
  isoDate: string; // YYYY-MM-DD
  createdBy: string;
  status: StockDocumentStatus;
  note?: string;
  lines: StockDocumentLine[];
}

export interface InventoryTransaction {
  id: string;
  referenceCode: string;
  sourceType: 'IMPORT' | 'EXPORT' | 'STOCKTAKE';
  productId: string;
  quantityBefore: number;
  delta: number;
  quantityAfter: number;
  isoDate: string;
  createdAt: string;
  actor: string;
}

export type StocktakeStatus = 'DRAFT' | 'COMPLETED' | 'CANCELLED';

export interface StocktakeLine {
  productId: string;
  systemQty: number;
  actualQty: number;
  note: string;
}

export interface StocktakeSlip {
  id: string;
  code: string;
  date: string;
  isoDate: string;
  createdBy: string;
  note: string;
  status: StocktakeStatus;
  items: StocktakeLine[];
}

export type AlertStatus = 'NEW' | 'READ' | 'PROCESSING' | 'RESOLVED';

export interface LowStockAlert {
  id: string;
  productId: string;
  qtyAtAlert: number;
  thresholdAtAlert: number;
  status: AlertStatus;
  createdAt: string;
  archived: boolean;
}

export type AccountStatus = 'ACTIVE' | 'DISABLED';

export interface UserAccount {
  id: string;
  username: string;
  fullName: string;
  email: string;
  phone: string;
  roles: RoleCode[];
  status: AccountStatus;
  directGrants: PermissionCode[];
  directRevokes: PermissionCode[];
}

export interface ScreenParams {
  docId?: string;
  docType?: StockDocumentType;
  stocktakeId?: string;
  accountId?: string;
  searchQuery?: string;
}
