import { useCallback, useEffect, useState } from "react";
import { api } from "./api";
import { useLive, type LiveEvent } from "./live";
import type { Menu, Settings, TableView } from "./types";

/** Loads data with `load`, and loads it again when a live event of one of `types` arrives. */
export function useLiveData<T>(load: () => Promise<T>, types: LiveEvent["type"][], deps: unknown[] = []) {
  const [data, setData] = useState<T | undefined>();
  const [error, setError] = useState<string>();
  // eslint-disable-next-line react-hooks/exhaustive-deps
  const reload = useCallback(() => load().then((d) => { setData(d); setError(undefined); }).catch((e) => setError(e.message)), deps);
  useEffect(() => void reload(), [reload]);
  useLive((e) => { if (types.includes(e.type)) void reload(); });
  return { data, error, reload, setData };
}

export const useMenu = () => useLiveData<Menu>(api.menu, ["MENU"]).data;
export const useSettings = () => useLiveData<Settings>(api.settings, ["SETTINGS"]).data;
export const useTables = () => useLiveData<TableView[]>(api.tables, ["TABLES", "BILL", "KOT"]);
