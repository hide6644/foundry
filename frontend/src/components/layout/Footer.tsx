import { useTranslation } from "react-i18next";
import { useAuth } from "../../features/auth/AuthProvider";

export function Footer() {
  const { t } = useTranslation();
  const { user } = useAuth();
  const year = new Date().getFullYear();

  return (
    <footer className="mt-auto border-t border-slate-200 bg-white">
      <div className="mx-auto flex max-w-7xl flex-col items-center justify-between gap-2 px-4 py-3 text-xs text-slate-500 sm:flex-row sm:px-6">
        <div>
          {user ? t("app.loggedInAs", { username: user.username }) : "\u00A0"}
        </div>
        <div>{t("app.copyright", { year })}</div>
      </div>
    </footer>
  );
}
