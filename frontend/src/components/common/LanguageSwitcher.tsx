import { Globe } from "lucide-react";
import { useTranslation } from "react-i18next";
import { getAppLanguage, setAppLanguage, type AppLanguage } from "../../i18n";
import { Button } from "../ui/Button";

export function LanguageSwitcher() {
  const { t } = useTranslation();
  const current: AppLanguage = getAppLanguage();
  const next: AppLanguage = current === "ja" ? "en" : "ja";

  const handleToggle = () => {
    void setAppLanguage(next);
  };

  return (
    <Button
      type="button"
      variant="ghost"
      size="sm"
      onClick={handleToggle}
      aria-label={t("lang.label")}
      className="text-slate-600 hover:text-slate-900"
    >
      <Globe className="h-4 w-4" aria-hidden="true" />
      <span>{next === "en" ? t("lang.switchToEn") : t("lang.switchToJa")}</span>
    </Button>
  );
}
