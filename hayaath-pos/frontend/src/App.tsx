import { Navigate, Route, Routes } from "react-router-dom";
import type { ReactNode } from "react";
import { session } from "./lib/api";
import type { Role } from "./lib/types";
import { PrintHost, ToastHost } from "./components/ui";
import { Login } from "./pages/Login";
import { CounterLayout } from "./pages/counter/CounterLayout";
import { TablesPage } from "./pages/counter/TablesPage";
import { TablePage } from "./pages/counter/TablePage";
import { BillsPage } from "./pages/counter/BillsPage";
import { ReportsPage } from "./pages/counter/ReportsPage";
import { SetupPage } from "./pages/counter/SetupPage";
import { CaptainHome, CaptainTable } from "./pages/captain/Captain";
import { Kitchen } from "./pages/Kitchen";

export function homeFor(role?: Role) {
  return role === "CAPTAIN" ? "/captain" : role ? "/counter" : "/login";
}

function Need({ roles, children }: { roles?: Role[]; children: ReactNode }) {
  const s = session.staff();
  if (!s || !session.token()) return <Navigate to="/login" replace />;
  if (roles && !roles.includes(s.role)) return <Navigate to={homeFor(s.role)} replace />;
  return <>{children}</>;
}

export function App() {
  return (
    <ToastHost>
      <PrintHost>
        <Routes>
          <Route path="/login" element={<Login />} />
          <Route path="/counter" element={<Need roles={["ADMIN", "CASHIER"]}><CounterLayout /></Need>}>
            <Route index element={<TablesPage />} />
            <Route path="table/:id" element={<TablePage />} />
            <Route path="bills" element={<BillsPage />} />
            <Route path="reports" element={<ReportsPage />} />
            <Route path="setup" element={<Need roles={["ADMIN"]}><SetupPage /></Need>} />
          </Route>
          <Route path="/captain" element={<Need><CaptainHome /></Need>} />
          <Route path="/captain/table/:id" element={<Need><CaptainTable /></Need>} />
          <Route path="/kitchen" element={<Need><Kitchen /></Need>} />
          <Route path="*" element={<Navigate to={homeFor(session.staff()?.role)} replace />} />
        </Routes>
      </PrintHost>
    </ToastHost>
  );
}
