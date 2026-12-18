import { NavLink, Outlet, useNavigate } from "react-router-dom";
import { api, session } from "../../lib/api";
import { useConnected } from "../../lib/live";
import { useSettings } from "../../lib/data";

export function CounterLayout() {
  const nav = useNavigate();
  const me = session.staff()!;
  const up = useConnected();
  const settings = useSettings();
  const logout = async () => {
    await api.logout().catch(() => {});
    session.clear();
    nav("/login");
  };
  return (
    <div className="counter">
      <header className="topbar">
        <div className="brand">{settings?.restaurantName ?? "Hayaath Palace"}</div>
        <nav>
          <NavLink to="/counter" end>Tables</NavLink>
          <NavLink to="/counter/bills">Bills</NavLink>
          <NavLink to="/kitchen">Kitchen</NavLink>
          <NavLink to="/counter/reports">Reports</NavLink>
          {me.role === "ADMIN" && <NavLink to="/counter/setup">Setup</NavLink>}
        </nav>
        <div className="me">
          <span className={`live ${up ? "up" : ""}`} title={up ? "Live updates on" : "Reconnecting…"} />
          {me.name}
          <button className="ghost" onClick={logout}>Log out</button>
        </div>
      </header>
      <main className="counter-main">
        <Outlet />
      </main>
    </div>
  );
}
