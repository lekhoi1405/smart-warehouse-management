import React, { useEffect } from "react";
import { WmsProvider, useWms } from "./context/WmsContext";
import { canAccessScreen, getFirstAccessibleScreen } from "./config/navigation";
import { Layout } from "./components/Layout";
import { LoginScreen } from "./screens/LoginScreen";
import { DashboardScreen } from "./screens/DashboardScreen";
import { InventoryScreen } from "./screens/InventoryScreen";
import { ProductsScreen } from "./screens/ProductsScreen";
import { SuppliersScreen } from "./screens/SuppliersScreen";
import { StockDocumentsScreen } from "./screens/StockDocumentsScreen";
import { StockDocumentFormScreen } from "./screens/StockDocumentFormScreen";
import { StockDocumentDetailScreen } from "./screens/StockDocumentDetailScreen";
import { StocktakingScreen } from "./screens/StocktakingScreen";
import { StocktakeFormScreen } from "./screens/StocktakeFormScreen";
import { LowStockAlertsScreen } from "./screens/LowStockAlertsScreen";
import { MovementStatisticsScreen } from "./screens/MovementStatisticsScreen";
import { ClosingStockScreen } from "./screens/ClosingStockScreen";
import { ReportExportScreen } from "./screens/ReportExportScreen";
import { UserAccountsScreen } from "./screens/UserAccountsScreen";
import { CreateAccountScreen } from "./screens/CreateAccountScreen";
import { AccountDetailScreen } from "./screens/AccountDetailScreen";

function AppRouter() {
  const { currentUser, activeScreen, can, navigate, showToast } = useWms();
  const allowed = currentUser ? canAccessScreen(activeScreen, can) : false;

  useEffect(() => {
    if (!currentUser || allowed) return;
    showToast('Bạn không có quyền truy cập trang này.', 'error');
    navigate(getFirstAccessibleScreen(can));
  }, [activeScreen, allowed, currentUser]);

  if (!currentUser || activeScreen === "login") {
    return <LoginScreen />;
  }

  if (!allowed) {
    return (
      <Layout>
        <div className="rounded border border-warning/30 bg-warning-container p-4 text-[14px] text-on-warning-container">
          Bạn không có quyền truy cập trang này. Đang chuyển đến trang bạn được phép sử dụng.
        </div>
      </Layout>
    );
  }

  const renderScreen = () => {
    switch (activeScreen) {
      case "dashboard":
        return <DashboardScreen />;
      case "inventory":
        return <InventoryScreen />;
      case "products":
        return <ProductsScreen />;
      case "suppliers":
        return <SuppliersScreen />;
      case "stock-documents":
        return <StockDocumentsScreen />;
      case "stock-document-form":
        return <StockDocumentFormScreen />;
      case "stock-document-detail":
        return <StockDocumentDetailScreen />;
      case "stocktaking":
        return <StocktakingScreen />;
      case "stocktake-form":
        return <StocktakeFormScreen />;
      case "low-stock-alerts":
        return <LowStockAlertsScreen />;
      case "movement-statistics":
        return <MovementStatisticsScreen />;
      case "closing-stock":
        return <ClosingStockScreen />;
      case "report-export":
        return <ReportExportScreen />;
      case "user-accounts":
        return <UserAccountsScreen />;
      case "account-create":
        return <CreateAccountScreen />;
      case "account-detail":
        return <AccountDetailScreen />;
      default:
        return <DashboardScreen />;
    }
  };

  return <Layout>{renderScreen()}</Layout>;
}

export default function App() {
  return (
    <WmsProvider>
      <AppRouter />
    </WmsProvider>
  );
}
