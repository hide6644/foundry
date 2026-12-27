import { format, isValid, parseISO } from "date-fns";
import { enUS, ja } from "date-fns/locale";
import type { AppLanguage } from "../i18n";

export function formatDate(value: string | Date | null | undefined, lang: AppLanguage): string {
  if (!value) {
    return "";
  }
  const date = typeof value === "string" ? parseISO(value) : value;
  if (!isValid(date)) {
    return "";
  }
  return format(date, lang === "ja" ? "yyyy/MM/dd" : "MM/dd/yyyy", {
    locale: lang === "ja" ? ja : enUS,
  });
}

export function formatDateTime(value: string | Date | null | undefined, lang: AppLanguage): string {
  if (!value) {
    return "";
  }
  const date = typeof value === "string" ? parseISO(value) : value;
  if (!isValid(date)) {
    return "";
  }
  return format(date, lang === "ja" ? "yyyy/MM/dd HH:mm" : "MM/dd/yyyy HH:mm", {
    locale: lang === "ja" ? ja : enUS,
  });
}
