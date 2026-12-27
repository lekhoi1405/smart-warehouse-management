import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import {
  AccountStatus,
  AlertStatus,
  InventoryTransaction,
  LowStockAlert,
  PermissionCode,
  Product,
  ProductStatus,
  RoleCode,
  ScreenId,
  ScreenParams,
  StockDocument,
  StockDocumentLine,
  StockDocumentType,
  StocktakeLine,
  StocktakeSlip,
  Supplier,
  SupplierStatus,
  UserAccount,
} from '../types/wms';
import { api, getAccessToken, paginationItems, setAccessToken } from '../services/api';
import { ROLE_PERMISSIONS, hasPermission } from '../data/seedData';

interface PersistedState {
  currentUserId: string | null;
  passwordHashes: Record<string, string>;
  activeScreen: ScreenId;
  screenParams: ScreenParams;
  products: Product[];
  suppliers: Supplier[];
  stockDocuments: StockDocument[];
  stocktakes: StocktakeSlip[];
  alerts: LowStockAlert[];
  accounts: UserAccount[];
  transactions: InventoryTransaction[];
}

const STORAGE_KEY = 'smart_wms_state_v1';
const DEMO_PASSWORD_HASH = '7c674a89f06eef191625321f840b0e353c8da32cbc0b17feadc6685af632de0e';

const DEFAULT_STATE: PersistedState = {
  currentUserId: null,
  passwordHashes: {
    'u-1': DEMO_PASSWORD_HASH,
    'u-2': DEMO_PASSWORD_HASH,
    'u-3': DEMO_PASSWORD_HASH,
    'u-4': DEMO_PASSWORD_HASH,
  },
  activeScreen: 'login',
  screenParams: {},
  products: [],
  suppliers: [],
  stockDocuments: [],
  stocktakes: [],
  alerts: [],
  accounts: [],
  transactions: [],
};

function loadState(): PersistedState {
  // Business data comes from the backend. Keep only the in-memory navigation state.
  return DEFAULT_STATE;
}

type Raw = Record<string, any>;

const asId = (value: unknown) => String(value ?? '');
const formatDate = (value?: string) => value ? new Date(`${value.slice(0, 10)}T00:00:00`).toLocaleDateString('en-GB') : '';
// Backend trả thời điểm theo UTC; đổi sang ngày Việt Nam (YYYY-MM-DD) để khớp với trang Thống kê.
const toVnIsoDate = (value?: string) => value ? new Date(value).toLocaleDateString('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }) : '';
const formatTimestamp = (value?: string) => value ? new Date(value).toLocaleString('en-GB', { timeZone: 'Asia/Ho_Chi_Minh' }) : '';

function mapAccount(raw: Raw): UserAccount {
  const backendPermissions = new Set<PermissionCode>();
  (raw.permissionNames ?? []).forEach((permission: string) => {
    backendPermissions.add(permission as PermissionCode);
    // The backend authorizes confirmation with the same write permissions.
    if (permission === 'STOCK_DOCUMENT_WRITE') backendPermissions.add('STOCK_DOCUMENT_APPROVE');
    if (permission === 'STOCKTAKE_WRITE') backendPermissions.add('STOCKTAKE_APPROVE');
  });
  const roles = (raw.roleNames ?? []).filter((role: string) => ['ADMIN', 'WAREHOUSE_MANAGER', 'WAREHOUSE_STAFF'].includes(role)) as RoleCode[];
  // ST-12: tách quyền kế thừa từ vai trò khỏi quyền cấp/thu hồi trực tiếp thay vì coi mọi quyền hiệu lực là "Cấp trực tiếp".
  const inherited = new Set<PermissionCode>(roles.flatMap((role) => ROLE_PERMISSIONS[role] ?? []));
  return {
    id: asId(raw.id), username: raw.username ?? '', fullName: raw.fullName ?? '', email: raw.email ?? '', phone: raw.phone ?? '',
    roles,
    status: raw.status ?? 'ACTIVE',
    directGrants: [...backendPermissions].filter((permission) => !inherited.has(permission)),
    directRevokes: [...inherited].filter((permission) => !backendPermissions.has(permission)),
  };
}

function mapProduct(raw: Raw, inventory?: Raw): Product {
  return {
    id: asId(raw.id), code: raw.productCode ?? '', name: raw.productName ?? '', category: raw.category ?? '', unit: raw.unit ?? '',
    quantityOnHand: inventory?.quantityOnHand ?? 0, minThreshold: raw.minStockThreshold ?? inventory?.minStockThreshold ?? 0,
    status: raw.status ?? 'ACTIVE', description: raw.description ?? '', updatedAt: formatTimestamp(inventory?.updatedAt),
  };
}

function mapSupplier(raw: Raw): Supplier {
  return { id: asId(raw.id), code: raw.supplierCode ?? '', name: raw.supplierName ?? '', contactName: raw.contactName ?? '', phone: raw.phone ?? '', email: raw.email ?? '', address: raw.address ?? '', status: raw.status ?? 'ACTIVE' };
}

function mapDocument(raw: Raw): StockDocument {
  return {
    id: asId(raw.id), code: raw.documentCode ?? '', type: raw.documentType ?? 'IMPORT', supplierId: raw.supplierId ? asId(raw.supplierId) : undefined,
    date: formatDate(raw.documentDate), isoDate: raw.documentDate ?? '', createdBy: asId(raw.createdBy), status: raw.status ?? 'DRAFT', note: raw.note ?? '',
    lines: (raw.details ?? []).map((line: Raw) => ({ productId: asId(line.productId), quantity: line.quantity ?? 0 })),
  };
}

function mapStocktake(raw: Raw): StocktakeSlip {
  return {
    id: asId(raw.id), code: raw.stocktakeCode ?? '', date: formatDate(raw.stocktakeDate), isoDate: raw.stocktakeDate ?? '', createdBy: asId(raw.createdBy), note: raw.note ?? '', status: raw.status ?? 'DRAFT',
    items: (raw.details ?? []).map((line: Raw) => ({ productId: asId(line.productId), systemQty: line.quantitySystem ?? 0, actualQty: line.quantityActual ?? 0, note: line.note ?? '' })),
  };
}

function mapAlert(raw: Raw): LowStockAlert {
  return { id: asId(raw.id), productId: asId(raw.productId), qtyAtAlert: raw.quantityAtAlert ?? 0, thresholdAtAlert: raw.thresholdAtAlert ?? 0, status: raw.status ?? 'NEW', createdAt: formatTimestamp(raw.createdAt), archived: Boolean(raw.archived) };
}

// Backend giới hạn 100 dòng mỗi trang nên phải tải lần lượt đến hết.
async function fetchAllPages(path: string): Promise<Raw[]> {
  const items: Raw[] = [];
  let current = 1;
  let pages = 1;
  do {
    const page = await api.get<{ result?: Raw[]; meta?: { pages?: number } }>(`${path}?current=${current}&pageSize=100`);
    items.push(...paginationItems<Raw>(page));
    pages = page.meta?.pages ?? 1;
    current += 1;
  } while (current <= pages);
  return items;
}

export interface ToastMessage {
  id: string;
  type: 'success' | 'error' | 'info';
  message: string;
}

interface WmsContextValue {
  currentUser: UserAccount | null;
  activeScreen: ScreenId;
  screenParams: ScreenParams;
  products: Product[];
  suppliers: Supplier[];
  stockDocuments: StockDocument[];
  stocktakes: StocktakeSlip[];
  alerts: LowStockAlert[];
  accounts: UserAccount[];
  transactions: InventoryTransaction[];
  toast: ToastMessage | null;
  dismissToast: () => void;
  showToast: (message: string, type?: 'success' | 'error' | 'info') => void;
  navigate: (screen: ScreenId, params?: ScreenParams) => void;
  loginWithCredentials: (username: string, password: string) => Promise<{ ok: boolean; reason?: 'INVALID' | 'DISABLED' }>;
  quickLoginByRole: (role: RoleCode) => void;
  logout: () => void;
  can: (permission: PermissionCode) => boolean;
  addProduct: (input: Omit<Product, 'id' | 'quantityOnHand' | 'updatedAt'>) => Promise<{ ok: boolean; error?: string }>;
  updateProduct: (id: string, input: Partial<Omit<Product, 'id' | 'quantityOnHand'>>) => Promise<void>;
  toggleProductStatus: (id: string, nextStatus: ProductStatus) => Promise<void>;
  addSupplier: (input: Omit<Supplier, 'id'>) => Promise<{ ok: boolean; error?: string }>;
  updateSupplier: (id: string, input: Partial<Omit<Supplier, 'id'>>) => Promise<void>;
  setSupplierStatus: (id: string, status: SupplierStatus) => Promise<void>;
  saveStockDocument: (payload: {
    id?: string;
    code: string;
    type: StockDocumentType;
    supplierId?: string;
    date: string;
    isoDate: string;
    note?: string;
    lines: StockDocumentLine[];
    submitForCheck: boolean;
  }) => Promise<string>;
  confirmStockDocument: (docId: string) => Promise<{ ok: boolean; error?: string }>;
  returnDocToDraft: (docId: string) => Promise<void>;
  cancelStockDocument: (docId: string) => Promise<void>;
  saveStocktake: (payload: {
    id?: string;
    code: string;
    date: string;
    isoDate: string;
    note: string;
    items: StocktakeLine[];
  }) => Promise<string>;
  confirmStocktake: (payload: {
    id?: string;
    code: string;
    date: string;
    isoDate: string;
    note: string;
    items: StocktakeLine[];
  }) => Promise<{ ok: boolean; error?: string }>;
  cancelStocktake: (id: string) => Promise<void>;
  updateAlertStatus: (id: string, status: AlertStatus) => Promise<void>;
  toggleAlertArchive: (id: string) => Promise<void>;
  createAccount: (input: {
    username: string;
    fullName: string;
    password: string;
    email?: string;
    phone?: string;
    role: RoleCode;
  }) => Promise<{ ok: boolean; error?: string }>;
  setAccountStatus: (id: string, status: AccountStatus) => Promise<void>;
  updateAccountRoles: (id: string, roles: RoleCode[]) => Promise<void>;
  updateAccountPermissions: (id: string, directGrants: PermissionCode[], directRevokes: PermissionCode[]) => Promise<void>;
  resetDemoData: () => void;
}

const WmsContext = createContext<WmsContextValue | null>(null);

const NOW_STAMP = '03/12/2026 10:30';

async function hashPassword(password: string): Promise<string> {
  const bytes = new TextEncoder().encode(password);
  const digest = await crypto.subtle.digest('SHA-256', bytes);
  return Array.from(new Uint8Array(digest), (byte) => byte.toString(16).padStart(2, '0')).join('');
}

function syncAlertsForProducts(
  products: Product[],
  existingAlerts: LowStockAlert[]
): LowStockAlert[] {
  const nextAlerts = existingAlerts.map((a) => ({ ...a }));
  products.forEach((p) => {
    if (p.status !== 'ACTIVE') return;
    if (p.quantityOnHand < p.minThreshold) {
      const openAlert = nextAlerts.find(
        (a) => a.productId === p.id && a.status !== 'RESOLVED' && !a.archived
      );
      if (!openAlert) {
        nextAlerts.unshift({
          id: `al-${Date.now()}-${p.id}`,
          productId: p.id,
          qtyAtAlert: p.quantityOnHand,
          thresholdAtAlert: p.minThreshold,
          status: 'NEW',
          createdAt: NOW_STAMP,
          archived: false,
        });
      }
    } else {
      nextAlerts.forEach((a) => {
        if (a.productId === p.id && a.status !== 'RESOLVED') {
          a.status = 'RESOLVED';
        }
      });
    }
  });
  return nextAlerts;
}

export function WmsProvider({ children }: { children: React.ReactNode }) {
  const [state, setState] = useState<PersistedState>(() => loadState());
  const [toast, setToast] = useState<ToastMessage | null>(null);

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(null), 3500);
    return () => clearTimeout(t);
  }, [toast]);

  const showToast = (message: string, type: 'success' | 'error' | 'info' = 'success') => {
    setToast({ id: String(Date.now()), message, type });
  };

  const dismissToast = () => setToast(null);

  const currentUser = state.accounts.find((a) => a.id === state.currentUserId) ?? null;

  const loadBackendData = useCallback(async (account: UserAccount) => {
    const has = (permission: PermissionCode) => hasPermission(account, permission);
    const jobs: Promise<unknown>[] = [];
    const slots: Record<string, unknown> = {};
    const load = <T,>(key: string, path: string) => {
      jobs.push(api.get<T>(path).then((value) => { slots[key] = value; }).catch(() => { slots[key] = null; }));
    };

    if (has('INVENTORY_VIEW')) load('inventory', '/inventory?current=1&pageSize=100');
    if (has('PRODUCT_MANAGE')) load('products', '/products?current=1&pageSize=100');
    // Người lập phiếu nhập cũng cần đọc danh sách nhà cung cấp (SRS UC-03).
    if (has('SUPPLIER_MANAGE') || has('STOCK_DOCUMENT_WRITE')) load('suppliers', '/suppliers?current=1&pageSize=100');
    if (has('STOCK_DOCUMENT_WRITE')) jobs.push(fetchAllPages('/stock-documents').then((items) => { slots.documentPage = items; }).catch(() => { slots.documentPage = null; }));
    if (has('STOCKTAKE_WRITE')) load('stocktakePage', '/stocktakes?current=1&pageSize=100');
    if (has('ALERT_VIEW')) load('alerts', '/low-stock-alerts?current=1&pageSize=100&includeResolved=true&archived=false');
    if (has('ACCOUNT_ADMIN')) load('accounts', '/admin/accounts?current=1&pageSize=100');
    await Promise.all(jobs);

    const inventory = paginationItems<Raw>(slots.inventory as any);
    let products = paginationItems<Raw>(slots.products as any).map((item) => mapProduct(item, inventory.find((inv) => inv.productId === item.id)));
    if (!products.length) products = inventory.map((item) => mapProduct({ id: item.productId, productCode: item.productCode, productName: item.productName, unit: item.unit, status: item.productStatus, minStockThreshold: item.minStockThreshold }, item));
    const suppliers = paginationItems<Raw>(slots.suppliers as any).map(mapSupplier);
    const documentSummaries = paginationItems<Raw>(slots.documentPage as any);
    const stocktakeSummaries = paginationItems<Raw>(slots.stocktakePage as any);
    const [documents, stocktakes] = await Promise.all([
      Promise.all(documentSummaries.map((item) => api.get<Raw>(`/stock-documents/${item.id}`).catch(() => item))).then((items) => items.map(mapDocument)),
      Promise.all(stocktakeSummaries.map((item) => api.get<Raw>(`/stocktakes/${item.id}`).catch(() => item))).then((items) => items.map(mapStocktake)),
    ]);
    const transactions: InventoryTransaction[] = [];
    if (has('STOCK_DOCUMENT_WRITE')) {
      const grouped = await Promise.all(documents.map((doc) => api.get<Raw[]>(`/stock-documents/${doc.id}/transactions`).catch(() => [])));
      grouped.flat().forEach((tx) => transactions.push({ id: asId(tx.id), referenceCode: '', sourceType: tx.transactionType === 'ADJUSTMENT' ? 'STOCKTAKE' : tx.transactionType, productId: asId(tx.productId), quantityBefore: tx.quantityBefore ?? 0, delta: tx.quantityChange ?? 0, quantityAfter: tx.quantityAfter ?? 0, isoDate: toVnIsoDate(tx.createdAt), createdAt: formatTimestamp(tx.createdAt), actor: '' }));
    }
    if (has('STOCKTAKE_WRITE')) {
      const grouped = await Promise.all(stocktakes.map((stocktake) => api.get<Raw[]>(`/stocktakes/${stocktake.id}/transactions`).catch(() => [])));
      grouped.forEach((items, index) => items.forEach((tx) => transactions.push({ id: `stocktake-${asId(tx.id)}`, referenceCode: stocktakes[index].code, sourceType: 'STOCKTAKE', productId: asId(tx.productId), quantityBefore: tx.quantityBefore ?? 0, delta: tx.quantityChange ?? 0, quantityAfter: tx.quantityAfter ?? 0, isoDate: toVnIsoDate(tx.createdAt), createdAt: formatTimestamp(tx.createdAt), actor: '' })));
    }
    const accounts = paginationItems<Raw>(slots.accounts as any).map(mapAccount);
    const me = accounts.find((item) => item.id === account.id) ?? account;
    setState((previous) => ({
      ...previous,
      accounts: accounts.length ? accounts : [me],
      products,
      suppliers,
      stockDocuments: documents,
      stocktakes,
      alerts: paginationItems<Raw>(slots.alerts as any).map(mapAlert),
      transactions,
      currentUserId: me.id,
    }));
  }, []);

  useEffect(() => {
    if (!getAccessToken()) return;
    api.get<Raw>('/auth/me').then((raw) => {
      const account = mapAccount(raw);
      setState((previous) => ({ ...previous, currentUserId: account.id, accounts: [account], activeScreen: 'dashboard' }));
      return loadBackendData(account);
    }).catch(() => {
      setAccessToken(null);
      setState((previous) => ({ ...previous, currentUserId: null, activeScreen: 'login' }));
    });
  }, [loadBackendData]);

  const navigate = (screen: ScreenId, params: ScreenParams = {}) => {
    setState((prev) => ({
      ...prev,
      activeScreen: screen,
      screenParams: params,
    }));
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const loginWithCredentials: WmsContextValue['loginWithCredentials'] = async (username, password) => {
    try {
      const session = await api.post<Raw>('/auth/login', { username: username.trim(), password });
      setAccessToken(session.accessToken);
      const account = mapAccount(session.account);
      const landing: ScreenId = account.roles.includes('ADMIN') && !account.roles.includes('WAREHOUSE_MANAGER') ? 'user-accounts' : account.roles.includes('WAREHOUSE_STAFF') && !account.roles.includes('WAREHOUSE_MANAGER') ? 'stock-documents' : 'dashboard';
      setState((prev) => ({ ...prev, currentUserId: account.id, accounts: [account], activeScreen: landing, screenParams: {} }));
      await loadBackendData(account);
      return { ok: true as const };
    } catch (error) {
      const message = error instanceof Error ? error.message.toLowerCase() : '';
      return { ok: false as const, reason: message.includes('disabled') ? 'DISABLED' as const : 'INVALID' as const };
    }
  };

  const quickLoginByRole = (role: RoleCode) => {
    void role;
    showToast('Đăng nhập nhanh chỉ dùng được với dữ liệu mẫu. Hãy nhập tài khoản backend.', 'info');
  };

  const logout = () => {
    void api.post('/auth/logout').catch(() => undefined);
    setAccessToken(null);
    setState((prev) => ({
      ...prev,
      currentUserId: null,
      accounts: [], products: [], suppliers: [], stockDocuments: [], stocktakes: [], alerts: [], transactions: [],
      activeScreen: 'login',
      screenParams: {},
    }));
  };

  const can = (permission: PermissionCode) => hasPermission(currentUser, permission);

  const addProduct = async (input: Omit<Product, 'id' | 'quantityOnHand' | 'updatedAt'>) => {
    try {
      const raw = await api.post<Raw>('/products', { productCode: input.code.trim().toUpperCase(), productName: input.name.trim(), category: input.category, unit: input.unit, description: input.description, minStockThreshold: input.minThreshold });
      const item = mapProduct(raw);
      setState((prev) => ({ ...prev, products: [item, ...prev.products] }));
      showToast(`Đã thêm sản phẩm ${item.code}`);
      return { ok: true };
    } catch (error) { return { ok: false, error: error instanceof Error ? error.message : 'Không thể thêm sản phẩm.' }; }
  };

  const updateProduct = async (id: string, input: Partial<Omit<Product, 'id' | 'quantityOnHand'>>) => {
    const product = state.products.find((item) => item.id === id);
    if (!product) return;
    await api.put('/products', { id: Number(id), productCode: input.code ?? product.code, productName: input.name ?? product.name, category: input.category ?? product.category, unit: input.unit ?? product.unit, description: input.description ?? product.description, minStockThreshold: input.minThreshold ?? product.minThreshold, status: input.status ?? product.status });
    if (currentUser) await loadBackendData(currentUser);
    showToast('Đã cập nhật thông tin sản phẩm');
  };

  const toggleProductStatus = async (id: string, nextStatus: ProductStatus) => {
    try {
      if (nextStatus === 'INACTIVE') await api.delete(`/products/${id}`);
      else {
        const product = state.products.find((item) => item.id === id);
        if (product) await api.put('/products', { id: Number(id), productCode: product.code, productName: product.name, category: product.category, unit: product.unit, description: product.description, minStockThreshold: product.minThreshold, status: 'ACTIVE' });
      }
      if (currentUser) await loadBackendData(currentUser);
      showToast(nextStatus === 'INACTIVE' ? 'Đã ngừng sử dụng sản phẩm' : 'Đã kích hoạt lại sản phẩm');
    } catch (error) {
      showToast(error instanceof Error ? error.message : 'Không thể cập nhật sản phẩm.', 'error');
    }
  };

  const addSupplier = async (input: Omit<Supplier, 'id'>) => {
    try {
      const raw = await api.post<Raw>('/suppliers', { supplierCode: input.code.trim().toUpperCase(), supplierName: input.name.trim(), contactName: input.contactName, phone: input.phone, email: input.email, address: input.address });
      const supplier = mapSupplier(raw);
      setState((prev) => ({ ...prev, suppliers: [supplier, ...prev.suppliers] }));
      showToast(`Đã thêm nhà cung cấp ${supplier.code}`);
      return { ok: true };
    } catch (error) { return { ok: false, error: error instanceof Error ? error.message : 'Không thể thêm nhà cung cấp.' }; }
  };

  const updateSupplier = async (id: string, input: Partial<Omit<Supplier, 'id'>>) => {
    const supplier = state.suppliers.find((item) => item.id === id);
    if (!supplier) return;
    await api.put('/suppliers', { id: Number(id), supplierCode: input.code ?? supplier.code, supplierName: input.name ?? supplier.name, contactName: input.contactName ?? supplier.contactName, phone: input.phone ?? supplier.phone, email: input.email ?? supplier.email, address: input.address ?? supplier.address, status: input.status ?? supplier.status });
    if (currentUser) await loadBackendData(currentUser);
    showToast('Đã cập nhật thông tin nhà cung cấp');
  };

  const setSupplierStatus = async (id: string, status: SupplierStatus) => {
    try {
      const supplier = state.suppliers.find((item) => item.id === id);
      if (supplier) await api.put('/suppliers', { id: Number(id), supplierCode: supplier.code, supplierName: supplier.name, contactName: supplier.contactName, phone: supplier.phone, email: supplier.email, address: supplier.address, status });
      if (currentUser) await loadBackendData(currentUser);
      showToast('Đã cập nhật trạng thái nhà cung cấp');
    } catch (error) { showToast(error instanceof Error ? error.message : 'Không thể cập nhật nhà cung cấp.', 'error'); }
  };

  const saveStockDocument: WmsContextValue['saveStockDocument'] = async (payload) => {
    if (getAccessToken()) {
      const body = { ...(payload.id ? { id: Number(payload.id) } : {}), documentCode: payload.code.trim().toUpperCase(), documentType: payload.type, supplierId: payload.type === 'IMPORT' && payload.supplierId ? Number(payload.supplierId) : null, documentDate: payload.isoDate, note: payload.note, details: payload.lines.map((line) => ({ productId: Number(line.productId), quantity: line.quantity })) };
      const saved: Raw = payload.id ? await api.put<Raw>('/stock-documents', body) : await api.post<Raw>('/stock-documents', body);
      if (payload.submitForCheck) await api.post(`/stock-documents/${saved.id}/submit`);
      if (currentUser) await loadBackendData(currentUser);
      showToast(payload.submitForCheck ? `Đã gửi xác nhận chứng từ ${payload.code}` : `Đã lưu bản nháp ${payload.code}`);
      return asId(saved.id);
    }
    const id = payload.id ?? `doc-${Date.now()}`;
    const existingDoc = state.stockDocuments.find((d) => d.id === id);
    if (existingDoc && existingDoc.status !== 'DRAFT') {
      showToast('Chỉ có thể chỉnh sửa chứng từ ở trạng thái bản nháp.', 'error');
      return id;
    }
    const doc: StockDocument = {
      id,
      code: payload.code.trim().toUpperCase(),
      type: payload.type,
      supplierId: payload.type === 'IMPORT' ? payload.supplierId : undefined,
      date: payload.date,
      isoDate: payload.isoDate,
      createdBy: currentUser?.fullName ?? 'Nguyễn Minh Tuấn',
      status: payload.submitForCheck ? 'PENDING_CHECK' : 'DRAFT',
      note: payload.note,
      lines: payload.lines,
    };
    setState((prev) => {
      const exists = prev.stockDocuments.some((d) => d.id === id);
      return {
        ...prev,
        stockDocuments: exists
          ? prev.stockDocuments.map((d) => (d.id === id ? doc : d))
          : [doc, ...prev.stockDocuments],
      };
    });
    showToast(payload.submitForCheck ? `Đã gửi xác nhận chứng từ ${doc.code}` : `Đã lưu bản nháp ${doc.code}`);
    return id;
  };

  const confirmStockDocument = async (docId: string) => {
    if (getAccessToken()) {
      try { await api.post(`/stock-documents/${docId}/confirm`); if (currentUser) await loadBackendData(currentUser); showToast('Đã xác nhận hoàn tất chứng từ và cập nhật tồn kho'); return { ok: true }; }
      catch (error) { return { ok: false, error: error instanceof Error ? error.message : 'Không thể xác nhận chứng từ.' }; }
    }
    const doc = state.stockDocuments.find((d) => d.id === docId);
    if (!doc) return { ok: false, error: 'Không tìm thấy chứng từ.' };
    if (doc.status === 'COMPLETED' || doc.status === 'CANCELLED') {
      return { ok: false, error: 'Chứng từ đã ở trạng thái kết thúc.' };
    }

    // Validate stock for EXPORT
    if (doc.type === 'EXPORT') {
      for (const line of doc.lines) {
        const prod = state.products.find((p) => p.id === line.productId);
        if (!prod || prod.quantityOnHand < line.quantity) {
          return {
            ok: false,
            error: `Không đủ tồn kho cho ${prod?.code ?? line.productId} (khả dụng: ${prod?.quantityOnHand ?? 0}, cần xuất: ${line.quantity}).`,
          };
        }
      }
    }

    const newTxs: InventoryTransaction[] = [];
    const nextProducts = state.products.map((p) => {
      const line = doc.lines.find((l) => l.productId === p.id);
      if (!line) return p;
      const delta = doc.type === 'IMPORT' ? line.quantity : -line.quantity;
      const after = Math.max(0, p.quantityOnHand + delta);
      newTxs.push({
        id: `tx-${Date.now()}-${p.id}`,
        referenceCode: doc.code,
        sourceType: doc.type,
        productId: p.id,
        quantityBefore: p.quantityOnHand,
        delta,
        quantityAfter: after,
        isoDate: doc.isoDate,
        createdAt: NOW_STAMP,
        actor: currentUser?.fullName ?? 'Nguyễn Minh Tuấn',
      });
      return { ...p, quantityOnHand: after, updatedAt: NOW_STAMP };
    });

    setState((prev) => ({
      ...prev,
      products: nextProducts,
      alerts: syncAlertsForProducts(nextProducts, prev.alerts),
      transactions: [...newTxs, ...prev.transactions],
      stockDocuments: prev.stockDocuments.map((d) =>
        d.id === docId ? { ...d, status: 'COMPLETED' } : d
      ),
    }));
    showToast(`Đã xác nhận hoàn tất ${doc.code} và cập nhật tồn kho`);
    return { ok: true };
  };

  const returnDocToDraft = async (docId: string) => {
    if (getAccessToken()) {
      try { await api.post(`/stock-documents/${docId}/return`); if (currentUser) await loadBackendData(currentUser); showToast('Đã trả chứng từ về bản nháp', 'info'); }
      catch (error) { showToast(error instanceof Error ? error.message : 'Không thể trả chứng từ về bản nháp.', 'error'); }
      return;
    }
    const doc = state.stockDocuments.find((d) => d.id === docId);
    if (!doc || !['PENDING_CHECK', 'RECORDED'].includes(doc.status)) return;
    setState((prev) => ({
      ...prev,
      stockDocuments: prev.stockDocuments.map((d) =>
        d.id === docId ? { ...d, status: 'DRAFT' } : d
      ),
    }));
    showToast('Đã trả chứng từ về trạng thái Bản nháp (DRAFT)', 'info');
  };

  const cancelStockDocument = async (docId: string) => {
    if (getAccessToken()) {
      try { await api.post(`/stock-documents/${docId}/cancel`); if (currentUser) await loadBackendData(currentUser); showToast('Đã hủy chứng từ', 'info'); }
      catch (error) { showToast(error instanceof Error ? error.message : 'Không thể hủy chứng từ.', 'error'); }
      return;
    }
    const doc = state.stockDocuments.find((d) => d.id === docId);
    if (!doc || !['DRAFT', 'PENDING_CHECK', 'RECORDED'].includes(doc.status)) return;
    setState((prev) => ({
      ...prev,
      stockDocuments: prev.stockDocuments.map((d) =>
        d.id === docId ? { ...d, status: 'CANCELLED' } : d
      ),
    }));
    showToast('Đã hủy chứng từ', 'info');
  };

  const saveStocktake: WmsContextValue['saveStocktake'] = async (payload) => {
    if (getAccessToken()) {
      const details = payload.items.map((item) => ({ productId: Number(item.productId), quantityActual: item.actualQty, note: item.note }));
      const saved = payload.id
        ? await api.put<Raw>('/stocktakes', { id: Number(payload.id), details })
        : await api.post<Raw>('/stocktakes', { stocktakeCode: payload.code.trim().toUpperCase(), stocktakeDate: payload.isoDate, note: payload.note, details });
      if (currentUser) await loadBackendData(currentUser);
      showToast(`Đã lưu bản nháp kiểm kê ${payload.code}`);
      return asId(saved.id);
    }
    const id = payload.id ?? `st-${Date.now()}`;
    const existingSlip = state.stocktakes.find((s) => s.id === id);
    if (existingSlip && existingSlip.status !== 'DRAFT') {
      showToast('Chỉ có thể chỉnh sửa phiếu kiểm kê ở trạng thái bản nháp.', 'error');
      return id;
    }
    const slip: StocktakeSlip = {
      id,
      code: payload.code.trim().toUpperCase(),
      date: payload.date,
      isoDate: payload.isoDate,
      createdBy: currentUser?.fullName ?? 'Nguyễn Minh Tuấn',
      note: payload.note,
      status: 'DRAFT',
      items: payload.items,
    };
    setState((prev) => {
      const exists = prev.stocktakes.some((s) => s.id === id);
      return {
        ...prev,
        stocktakes: exists
          ? prev.stocktakes.map((s) => (s.id === id ? slip : s))
          : [slip, ...prev.stocktakes],
      };
    });
    showToast(`Đã lưu bản nháp kiểm kê ${slip.code}`);
    return id;
  };

  const confirmStocktake: WmsContextValue['confirmStocktake'] = async (payload) => {
    if (getAccessToken()) {
      try {
        const details = payload.items.map((item) => ({ productId: Number(item.productId), quantityActual: item.actualQty, note: item.note }));
        const draft = payload.id
          ? await api.put<Raw>('/stocktakes', { id: Number(payload.id), details })
          : await api.post<Raw>('/stocktakes', { stocktakeCode: payload.code.trim().toUpperCase(), stocktakeDate: payload.isoDate, note: payload.note, details });
        await api.post(`/stocktakes/${draft.id}/confirm`);
        if (currentUser) await loadBackendData(currentUser);
        showToast(`Đã xác nhận kiểm kê ${payload.code} và điều chỉnh tồn kho`);
        return { ok: true };
      } catch (error) { return { ok: false, error: error instanceof Error ? error.message : 'Không thể xác nhận phiếu kiểm kê.' }; }
    }
    const id = payload.id ?? `st-${Date.now()}`;
    const existingSlip = state.stocktakes.find((s) => s.id === id);
    if (existingSlip && existingSlip.status !== 'DRAFT') {
      return { ok: false, error: 'Chỉ có thể xác nhận phiếu kiểm kê ở trạng thái bản nháp.' };
    }
    const seenProducts = new Set<string>();
    for (const item of payload.items) {
      if (!state.products.some((p) => p.id === item.productId)) {
        return { ok: false, error: 'Phiếu kiểm kê có sản phẩm không hợp lệ.' };
      }
      if (seenProducts.has(item.productId)) {
        return { ok: false, error: 'Không được chọn trùng sản phẩm trong phiếu kiểm kê.' };
      }
      seenProducts.add(item.productId);
      if (!Number.isInteger(item.actualQty) || item.actualQty < 0) {
        return { ok: false, error: 'Số lượng thực tế phải là số nguyên không âm.' };
      }
    }
    const slip: StocktakeSlip = {
      id,
      code: payload.code.trim().toUpperCase(),
      date: payload.date,
      isoDate: payload.isoDate,
      createdBy: currentUser?.fullName ?? 'Nguyễn Minh Tuấn',
      note: payload.note,
      status: 'COMPLETED',
      items: payload.items,
    };

    const newTxs: InventoryTransaction[] = [];
    const nextProducts = state.products.map((p) => {
      const item = payload.items.find((i) => i.productId === p.id);
      if (!item) return p;
      const delta = item.actualQty - p.quantityOnHand;
      if (delta !== 0) {
        newTxs.push({
          id: `tx-${Date.now()}-${p.id}`,
          referenceCode: slip.code,
          sourceType: 'STOCKTAKE',
          productId: p.id,
          quantityBefore: p.quantityOnHand,
          delta,
          quantityAfter: item.actualQty,
          isoDate: slip.isoDate,
          createdAt: NOW_STAMP,
          actor: currentUser?.fullName ?? 'Nguyễn Minh Tuấn',
        });
      }
      return { ...p, quantityOnHand: item.actualQty, updatedAt: NOW_STAMP };
    });

    setState((prev) => {
      const exists = prev.stocktakes.some((s) => s.id === id);
      return {
        ...prev,
        products: nextProducts,
        alerts: syncAlertsForProducts(nextProducts, prev.alerts),
        transactions: [...newTxs, ...prev.transactions],
        stocktakes: exists
          ? prev.stocktakes.map((s) => (s.id === id ? slip : s))
          : [slip, ...prev.stocktakes],
      };
    });
    showToast(`Đã xác nhận kiểm kê ${slip.code} và điều chỉnh tồn kho`);
    return { ok: true };
  };

  const cancelStocktake = async (id: string) => {
    if (getAccessToken()) {
      try { await api.post(`/stocktakes/${id}/cancel`); if (currentUser) await loadBackendData(currentUser); showToast('Đã hủy phiếu kiểm kê', 'info'); }
      catch (error) { showToast(error instanceof Error ? error.message : 'Không thể hủy phiếu kiểm kê.', 'error'); }
      return;
    }
    if (state.stocktakes.find((s) => s.id === id)?.status !== 'DRAFT') return;
    setState((prev) => ({
      ...prev,
      stocktakes: prev.stocktakes.map((s) => (s.id === id ? { ...s, status: 'CANCELLED' } : s)),
    }));
    showToast('Đã hủy phiếu kiểm kê', 'info');
  };

  const updateAlertStatus = async (id: string, status: AlertStatus) => {
    if (getAccessToken()) {
      try {
        const action = status === 'NEW' ? 'unread' : status === 'READ' ? 'read' : status === 'PROCESSING' ? 'process' : null;
        if (action) await api.post(`/low-stock-alerts/${id}/${action}`);
        if (currentUser) await loadBackendData(currentUser);
      } catch (error) { showToast(error instanceof Error ? error.message : 'Không thể cập nhật cảnh báo.', 'error'); }
      return;
    }
    setState((prev) => ({
      ...prev,
      alerts: prev.alerts.map((a) => (a.id === id ? { ...a, status } : a)),
    }));
    showToast('Đã cập nhật trạng thái cảnh báo');
  };

  const toggleAlertArchive = async (id: string) => {
    if (getAccessToken()) {
      try {
        const alert = state.alerts.find((item) => item.id === id);
        await api.post(`/low-stock-alerts/${id}/${alert?.archived ? 'restore' : 'archive'}`);
        if (currentUser) await loadBackendData(currentUser);
        showToast('Đã cập nhật lưu trữ cảnh báo');
      } catch (error) { showToast(error instanceof Error ? error.message : 'Không thể cập nhật lưu trữ.', 'error'); }
      return;
    }
    setState((prev) => ({
      ...prev,
      alerts: prev.alerts.map((a) => (a.id === id ? { ...a, archived: !a.archived } : a)),
    }));
    showToast('Đã cập nhật lưu trữ cảnh báo');
  };

  const createAccount: WmsContextValue['createAccount'] = async (input) => {
    if (getAccessToken()) {
      try {
        await api.post('/admin/accounts', { username: input.username.trim(), password: input.password, fullName: input.fullName.trim(), email: input.email || null, phone: input.phone || null, roleNames: [input.role] });
        if (currentUser) await loadBackendData(currentUser);
        showToast(`Đã tạo tài khoản ${input.username}`);
        return { ok: true };
      } catch (error) { return { ok: false, error: error instanceof Error ? error.message : 'Không thể tạo tài khoản.' }; }
    }
    const cleanUsername = input.username.trim().toLowerCase();
    if (!cleanUsername || !input.fullName.trim() || !input.password) {
      return { ok: false, error: 'Vui lòng nhập tên đăng nhập, họ tên và mật khẩu.' };
    }
    if (input.password.length < 6) {
      return { ok: false, error: 'Mật khẩu phải có ít nhất 6 ký tự.' };
    }
    if (state.accounts.some((a) => a.username.toLowerCase() === cleanUsername)) {
      return { ok: false, error: `Tên đăng nhập ${input.username} đã tồn tại.` };
    }
    const passwordHash = await hashPassword(input.password);
    const acc: UserAccount = {
      id: `u-${Date.now()}`,
      username: cleanUsername,
      fullName: input.fullName.trim(),
      email: (input.email ?? '').trim() || `${cleanUsername}@smartwms.vn`,
      phone: (input.phone ?? '').trim() || '—',
      roles: [input.role],
      status: 'ACTIVE',
      directGrants: [],
      directRevokes: [],
    };
    setState((prev) => ({
      ...prev,
      accounts: [acc, ...prev.accounts],
      passwordHashes: { ...prev.passwordHashes, [acc.id]: passwordHash },
    }));
    showToast(`Đã tạo tài khoản ${acc.username}`);
    return { ok: true };
  };

  const setAccountStatus = async (id: string, status: AccountStatus) => {
    if (getAccessToken()) {
      await api.put(`/admin/accounts/${id}/status`, { status });
      if (currentUser) await loadBackendData(currentUser);
      showToast(status === 'DISABLED' ? 'Đã vô hiệu hóa tài khoản' : 'Đã kích hoạt tài khoản');
      return;
    }
    setState((prev) => {
      const disablingCurrentUser = status === 'DISABLED' && prev.currentUserId === id;
      return {
        ...prev,
        accounts: prev.accounts.map((a) => (a.id === id ? { ...a, status } : a)),
        ...(disablingCurrentUser ? { currentUserId: null, activeScreen: 'login' as const, screenParams: {} } : {}),
      };
    });
    showToast(status === 'DISABLED' ? 'Đã vô hiệu hóa tài khoản' : 'Đã kích hoạt tài khoản');
  };

  const updateAccountRoles = async (id: string, roles: RoleCode[]) => {
    if (getAccessToken()) {
      await api.put(`/admin/accounts/${id}/roles`, { roleNames: roles });
      if (currentUser) await loadBackendData(currentUser);
      showToast('Đã cập nhật vai trò tài khoản');
      return;
    }
    setState((prev) => ({
      ...prev,
      accounts: prev.accounts.map((a) => (a.id === id ? { ...a, roles } : a)),
    }));
    showToast('Đã cập nhật vai trò tài khoản');
  };

  const updateAccountPermissions = async (
    id: string,
    directGrants: PermissionCode[],
    directRevokes: PermissionCode[]
  ) => {
    if (getAccessToken()) {
      const supported = new Set<PermissionCode>(['ACCOUNT_ADMIN', 'PRODUCT_MANAGE', 'SUPPLIER_MANAGE', 'STOCK_DOCUMENT_WRITE', 'INVENTORY_VIEW', 'STOCKTAKE_WRITE', 'ALERT_VIEW', 'ALERT_MANAGE', 'STATISTICS_VIEW', 'REPORT_EXPORT']);
      const target = state.accounts.find((a) => a.id === id);
      const inherited = (target?.roles ?? []).flatMap((role) => ROLE_PERMISSIONS[role] ?? []);
      const effective = new Set<PermissionCode>([...inherited, ...directGrants].filter((permission) => supported.has(permission)));
      directRevokes.forEach((permission) => effective.delete(permission));
      await api.put(`/admin/accounts/${id}/permissions`, { permissionNames: [...effective] });
      if (currentUser) await loadBackendData(currentUser);
      showToast('Đã lưu thay đổi phân quyền chi tiết');
      return;
    }
    setState((prev) => ({
      ...prev,
      accounts: prev.accounts.map((a) =>
        a.id === id ? { ...a, directGrants, directRevokes } : a
      ),
    }));
    showToast('Đã lưu thay đổi phân quyền chi tiết');
  };

  const resetDemoData = () => {
    localStorage.removeItem(STORAGE_KEY);
    setState(DEFAULT_STATE);
    showToast('Đã khôi phục dữ liệu mẫu ban đầu', 'info');
  };

  return (
    <WmsContext.Provider
      value={{
        currentUser,
        activeScreen: state.activeScreen,
        screenParams: state.screenParams,
        products: state.products,
        suppliers: state.suppliers,
        stockDocuments: state.stockDocuments,
        stocktakes: state.stocktakes,
        alerts: state.alerts,
        accounts: state.accounts,
        transactions: state.transactions,
        toast,
        dismissToast,
        showToast,
        navigate,
        loginWithCredentials,
        quickLoginByRole,
        logout,
        can,
        addProduct,
        updateProduct,
        toggleProductStatus,
        addSupplier,
        updateSupplier,
        setSupplierStatus,
        saveStockDocument,
        confirmStockDocument,
        returnDocToDraft,
        cancelStockDocument,
        saveStocktake,
        confirmStocktake,
        cancelStocktake,
        updateAlertStatus,
        toggleAlertArchive,
        createAccount,
        setAccountStatus,
        updateAccountRoles,
        updateAccountPermissions,
        resetDemoData,
      }}
    >
      {children}
    </WmsContext.Provider>
  );
}

export function useWms() {
  const ctx = useContext(WmsContext);
  if (!ctx) throw new Error('useWms must be used within WmsProvider');
  return ctx;
}
