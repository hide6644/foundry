import i18n from "i18next";
import { initReactI18next } from "react-i18next";
import en from "./en.json";
import ja from "./ja.json";

export type AppLanguage = "ja" | "en";

export const LOCALE_STORAGE_KEY = "foundry.locale";

function normalizeLanguage(raw: string | null | undefined): AppLanguage | null {
  if (!raw) {
    return null;
  }
  const lower = raw.toLowerCase();
  if (lower.startsWith("ja")) {
    return "ja";
  }
  if (lower.startsWith("en")) {
    return "en";
  }
  return null;
}

function detectInitialLanguage(): AppLanguage {
  if (typeof window !== "undefined") {
    try {
      const stored = normalizeLanguage(window.localStorage.getItem(LOCALE_STORAGE_KEY));
      if (stored) {
        return stored;
      }
    } catch {
      // Ignore storage errors (e.g., restricted environments)
    }
    const browserLang = normalizeLanguage(window.navigator.language);
    if (browserLang) {
      return browserLang;
    }
  }
  return "en";
}

const initialLanguage = detectInitialLanguage();

void i18n.use(initReactI18next).init({
  resources: {
    en: { translation: en },
    ja: { translation: ja },
  },
  lng: initialLanguage,
  fallbackLng: "en",
  interpolation: {
    escapeValue: false,
  },
});

if (typeof document !== "undefined") {
  document.documentElement.lang = initialLanguage;
}

export function getAppLanguage(): AppLanguage {
  return normalizeLanguage(i18n.resolvedLanguage ?? i18n.language) ?? "en";
}

export async function setAppLanguage(lang: AppLanguage): Promise<void> {
  await i18n.changeLanguage(lang);
  if (typeof window !== "undefined") {
    try {
      window.localStorage.setItem(LOCALE_STORAGE_KEY, lang);
    } catch {
      // Ignore storage errors
    }
  }
  if (typeof document !== "undefined") {
    document.documentElement.lang = lang;
  }
}

export default i18n;
