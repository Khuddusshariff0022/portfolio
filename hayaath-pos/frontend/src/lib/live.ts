import { Client } from "@stomp/stompjs";
import { useEffect, useRef, useState } from "react";

export interface LiveEvent { type: "TABLES" | "KOT" | "BILL" | "MENU" | "SETTINGS"; tableId: number }
type Listener = (e: LiveEvent) => void;

const listeners = new Set<Listener>();
const statusListeners = new Set<(up: boolean) => void>();
let client: Client | null = null;
let connected = false;

function ensure() {
  if (client) return;
  const proto = location.protocol === "https:" ? "wss" : "ws";
  client = new Client({
    brokerURL: `${proto}://${location.host}/ws`,
    reconnectDelay: 2000,
    onConnect: () => {
      connected = true;
      statusListeners.forEach((l) => l(true));
      client!.subscribe("/topic/events", (m) => {
        const e = JSON.parse(m.body) as LiveEvent;
        listeners.forEach((l) => l(e));
      });
      // after a reconnect, everyone reloads in case they missed something
      listeners.forEach((l) => l({ type: "TABLES", tableId: 0 }));
    },
    onWebSocketClose: () => {
      connected = false;
      statusListeners.forEach((l) => l(false));
    },
  });
  client.activate();
}

/** Calls `onEvent` whenever another screen changes something. */
export function useLive(onEvent: Listener) {
  const ref = useRef(onEvent);
  ref.current = onEvent;
  useEffect(() => {
    ensure();
    const l: Listener = (e) => ref.current(e);
    listeners.add(l);
    return () => void listeners.delete(l);
  }, []);
}

/** true while the live connection to the counter server is up. */
export function useConnected() {
  const [up, setUp] = useState(connected);
  useEffect(() => {
    ensure();
    statusListeners.add(setUp);
    return () => void statusListeners.delete(setUp);
  }, []);
  return up;
}

/** Re-renders every `ms` so "12 min" timers move. */
export function useTick(ms = 30000) {
  const [now, setNow] = useState(Date.now());
  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), ms);
    return () => clearInterval(t);
  }, [ms]);
  return now;
}
