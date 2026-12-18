import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { api, session } from "../lib/api";
import { homeFor } from "../App";

/** PIN pad: works with a touch screen, a mouse, or the keyboard. */
export function Login() {
  const nav = useNavigate();
  const [pin, setPin] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  const submit = async (p = pin) => {
    if (p.length < 4 || busy) return;
    setBusy(true);
    try {
      const r = await api.login(p);
      session.save(r.token, r.staff);
      nav(homeFor(r.staff.role), { replace: true });
    } catch (e) {
      setError((e as Error).message);
      setPin("");
    } finally {
      setBusy(false);
    }
  };

  const press = (d: string) => {
    setError("");
    if (d === "⌫") setPin((p) => p.slice(0, -1));
    else if (d === "OK") void submit();
    else setPin((p) => (p.length < 6 ? p + d : p));
  };

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (/^\d$/.test(e.key)) press(e.key);
      else if (e.key === "Backspace") press("⌫");
      else if (e.key === "Enter") press("OK");
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  });

  return (
    <div className="login">
      <div className="login-card">
        <img src="/icon.svg" alt="" width={56} height={56} />
        <h1>Hayaath Palace</h1>
        <p className="muted">Enter your PIN</p>
        <div className="pin-dots" aria-label={`${pin.length} digits entered`}>
          {Array.from({ length: Math.max(4, pin.length) }).map((_, i) => <span key={i} className={i < pin.length ? "on" : ""} />)}
        </div>
        <p className="login-error" role="alert">{error}</p>
        <div className="pad">
          {["1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "OK"].map((d) => (
            <button key={d} onClick={() => press(d)} className={d === "OK" ? "primary" : ""} disabled={busy} aria-label={d === "⌫" ? "Delete" : d}>{d}</button>
          ))}
        </div>
      </div>
    </div>
  );
}
