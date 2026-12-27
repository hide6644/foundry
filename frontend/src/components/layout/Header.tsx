import { useEffect, useRef, useState } from "react";
import { ChevronDown, LogOut, Menu, User as UserIcon, X } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link, NavLink } from "react-router";
import { useAuth } from "../../features/auth/AuthProvider";
import { cn } from "../../lib/utils";
import { LanguageSwitcher } from "../common/LanguageSwitcher";
import { Badge } from "../ui/Badge";
import { Button } from "../ui/Button";

export function Header() {
  const { t } = useTranslation();
  const { user, isAuthenticated, isAdmin, logout } = useAuth();
  const [adminMenuOpen, setAdminMenuOpen] = useState(false);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const adminMenuRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    if (!adminMenuOpen) {
      return;
    }
    const handleMouseDown = (event: MouseEvent) => {
      if (adminMenuRef.current && !adminMenuRef.current.contains(event.target as Node)) {
        setAdminMenuOpen(false);
      }
    };
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        setAdminMenuOpen(false);
      }
    };
    document.addEventListener("mousedown", handleMouseDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("mousedown", handleMouseDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, [adminMenuOpen]);

  const navLinkClass = ({ isActive }: { isActive: boolean }) =>
    cn(
      "rounded-md px-3 py-1.5 text-sm font-medium transition-colors",
      isActive
        ? "bg-sky-50 text-sky-800"
        : "text-slate-600 hover:bg-slate-100 hover:text-slate-900",
    );

  const mobileLinkClass = ({ isActive }: { isActive: boolean }) =>
    cn(
      "block rounded-md px-3 py-2 text-sm font-medium transition-colors",
      isActive
        ? "bg-sky-50 text-sky-800"
        : "text-slate-700 hover:bg-slate-100 hover:text-slate-900",
    );

  const closeMenus = () => {
    setAdminMenuOpen(false);
    setMobileMenuOpen(false);
  };

  return (
    <header className="sticky top-0 z-30 border-b border-slate-200 bg-white">
      <div className="mx-auto flex h-14 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6">
        <div className="flex items-center gap-6">
          <Link
            to={isAuthenticated ? "/" : "/login"}
            onClick={closeMenus}
            className="text-lg font-bold tracking-tight text-sky-800"
          >
            {t("app.name")}
          </Link>

          <nav className="hidden items-center gap-1 sm:flex" aria-label={t("nav.mainNavigation")}>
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
                  <div ref={adminMenuRef} className="relative">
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
          {isAuthenticated && user && (
            <div className="hidden items-center gap-1.5 pr-1 text-xs text-slate-600 md:inline-flex">
              <UserIcon className="h-3.5 w-3.5 text-slate-400" aria-hidden="true" />
              <span className="font-medium text-slate-700">{user.username}</span>
              {isAdmin && <Badge variant="info">{t("roles.shortAdmin")}</Badge>}
            </div>
          )}
          <LanguageSwitcher />
          {isAuthenticated && (
            <Button
              variant="ghost"
              size="sm"
              onClick={() => {
                closeMenus();
                void logout();
              }}
              className="hidden text-slate-600 hover:text-slate-900 sm:inline-flex"
            >
              <LogOut className="h-4 w-4" aria-hidden="true" />
              <span>{t("nav.logout")}</span>
            </Button>
          )}
          <button
            type="button"
            onClick={() => setMobileMenuOpen((prev) => !prev)}
            aria-label={t("nav.toggleMenu")}
            aria-expanded={mobileMenuOpen}
            className="inline-flex h-9 w-9 items-center justify-center rounded-md border border-slate-200 text-slate-600 hover:bg-slate-100 sm:hidden"
          >
            {mobileMenuOpen ? (
              <X className="h-5 w-5" aria-hidden="true" />
            ) : (
              <Menu className="h-5 w-5" aria-hidden="true" />
            )}
          </button>
        </div>
      </div>

      {mobileMenuOpen && (
        <div className="space-y-1 border-t border-slate-200 bg-white px-4 py-3 sm:hidden">
          {!isAuthenticated ? (
            <NavLink to="/login" onClick={closeMenus} className={mobileLinkClass}>
              {t("nav.login")}
            </NavLink>
          ) : (
            <>
              {user && (
                <div className="mb-2 flex items-center gap-1.5 border-b border-slate-100 px-3 pb-2 text-xs text-slate-600">
                  <UserIcon className="h-3.5 w-3.5 text-slate-400" aria-hidden="true" />
                  <span className="font-medium text-slate-700">{user.username}</span>
                  {isAdmin && <Badge variant="info">{t("roles.shortAdmin")}</Badge>}
                </div>
              )}
              <NavLink to="/" end onClick={closeMenus} className={mobileLinkClass}>
                {t("nav.top")}
              </NavLink>
              <NavLink to="/profile" onClick={closeMenus} className={mobileLinkClass}>
                {t("nav.profile")}
              </NavLink>
              {isAdmin && (
                <div className="mt-1 space-y-1 border-t border-slate-100 pt-2">
                  <NavLink to="/admin" end onClick={closeMenus} className={mobileLinkClass}>
                    {t("nav.adminTop")}
                  </NavLink>
                  <NavLink to="/admin/master" end onClick={closeMenus} className={mobileLinkClass}>
                    {t("nav.master")}
                  </NavLink>
                  <NavLink
                    to="/admin/master/users"
                    onClick={closeMenus}
                    className={mobileLinkClass}
                  >
                    {t("nav.users")}
                  </NavLink>
                  <NavLink
                    to="/admin/active-users"
                    onClick={closeMenus}
                    className={mobileLinkClass}
                  >
                    {t("nav.activeUsers")}
                  </NavLink>
                </div>
              )}
              <div className="border-t border-slate-100 pt-2">
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => {
                    closeMenus();
                    void logout();
                  }}
                  className="w-full justify-start text-slate-600 hover:text-slate-900"
                >
                  <LogOut className="h-4 w-4" aria-hidden="true" />
                  <span>{t("nav.logout")}</span>
                </Button>
              </div>
            </>
          )}
        </div>
      )}
    </header>
  );
}
