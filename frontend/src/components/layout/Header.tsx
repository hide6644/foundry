import { useState } from "react";
import { ChevronDown, LogOut } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link, NavLink } from "react-router";
import { useAuth } from "../../features/auth/AuthProvider";
import { cn } from "../../lib/utils";
import { LanguageSwitcher } from "../common/LanguageSwitcher";
import { Button } from "../ui/Button";

export function Header() {
  const { t } = useTranslation();
  const { isAuthenticated, isAdmin, logout } = useAuth();
  const [adminMenuOpen, setAdminMenuOpen] = useState(false);

  const navLinkClass = ({ isActive }: { isActive: boolean }) =>
    cn(
      "rounded-md px-3 py-1.5 text-sm font-medium transition-colors",
      isActive
        ? "bg-sky-50 text-sky-800"
        : "text-slate-600 hover:bg-slate-100 hover:text-slate-900",
    );

  return (
    <header className="sticky top-0 z-30 border-b border-slate-200 bg-white">
      <div className="mx-auto flex h-14 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6">
        <div className="flex items-center gap-6">
          <Link
            to={isAuthenticated ? "/" : "/login"}
            className="text-lg font-bold tracking-tight text-sky-800"
          >
            {t("app.name")}
          </Link>

          <nav className="flex items-center gap-1" aria-label="Main Navigation">
            {!isAuthenticated ? (
              <NavLink to="/login" className={navLinkClass}>
                {t("nav.login")}
              </NavLink>
            ) : (
              <>
                <NavLink to="/" end className={navLinkClass}>
                  {t("nav.top")}
                </NavLink>
                <NavLink to="/profile" className={navLinkClass}>
                  {t("nav.profile")}
                </NavLink>
                {isAdmin && (
                  <div className="relative">
                    <button
                      type="button"
                      onClick={() => setAdminMenuOpen((prev) => !prev)}
                      aria-expanded={adminMenuOpen}
                      className="inline-flex items-center gap-1 rounded-md px-3 py-1.5 text-sm font-medium text-slate-600 transition-colors hover:bg-slate-100 hover:text-slate-900"
                    >
                      <span>{t("nav.admin")}</span>
                      <ChevronDown className="h-4 w-4" aria-hidden="true" />
                    </button>
                    {adminMenuOpen && (
                      <div
                        className="absolute left-0 top-full z-40 mt-1 w-48 rounded-md border border-slate-200 bg-white py-1 shadow-lg"
                        role="menu"
                      >
                        <Link
                          to="/admin"
                          role="menuitem"
                          onClick={() => setAdminMenuOpen(false)}
                          className="block px-4 py-2 text-sm text-slate-700 hover:bg-slate-100"
                        >
                          {t("nav.adminTop")}
                        </Link>
                        <Link
                          to="/admin/master"
                          role="menuitem"
                          onClick={() => setAdminMenuOpen(false)}
                          className="block px-4 py-2 text-sm text-slate-700 hover:bg-slate-100"
                        >
                          {t("nav.master")}
                        </Link>
                        <Link
                          to="/admin/master/users"
                          role="menuitem"
                          onClick={() => setAdminMenuOpen(false)}
                          className="block px-4 py-2 text-sm text-slate-700 hover:bg-slate-100"
                        >
                          {t("nav.users")}
                        </Link>
                        <Link
                          to="/admin/active-users"
                          role="menuitem"
                          onClick={() => setAdminMenuOpen(false)}
                          className="block px-4 py-2 text-sm text-slate-700 hover:bg-slate-100"
                        >
                          {t("nav.activeUsers")}
                        </Link>
                      </div>
                    )}
                  </div>
                )}
              </>
            )}
          </nav>
        </div>

        <div className="flex items-center gap-2">
          <LanguageSwitcher />
          {isAuthenticated && (
            <Button
              variant="ghost"
              size="sm"
              onClick={() => void logout()}
              className="text-slate-600 hover:text-slate-900"
            >
              <LogOut className="h-4 w-4" aria-hidden="true" />
              <span>{t("nav.logout")}</span>
            </Button>
          )}
        </div>
      </div>
    </header>
  );
}
