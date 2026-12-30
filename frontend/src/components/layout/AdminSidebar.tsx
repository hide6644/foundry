import { Shield } from "lucide-react";
import { useTranslation } from "react-i18next";
import { NavLink } from "react-router";
import { cn } from "../../lib/utils";
import { ADMIN_NAV_ITEMS } from "./adminNavItems";

export function AdminSidebar() {
  const { t } = useTranslation();

  const linkClass = ({ isActive }: { isActive: boolean }) =>
    cn(
      "flex items-center gap-2 rounded-md px-3 py-2 text-sm font-medium transition-colors",
      isActive
        ? "bg-sky-100 text-sky-900"
        : "text-slate-700 hover:bg-slate-100 hover:text-slate-900",
    );

  return (
    <aside
      aria-label={t("nav.admin")}
      className="w-full shrink-0 rounded-lg border border-slate-200 bg-white p-4 shadow-sm lg:w-60"
    >
      <h2 className="mb-3 flex items-center gap-2 px-3 text-xs font-semibold uppercase tracking-wider text-slate-500">
        <Shield className="h-3.5 w-3.5" aria-hidden="true" />
        <span>{t("nav.admin")}</span>
      </h2>
      <nav className="space-y-1">
        {ADMIN_NAV_ITEMS.map((item) => {
          const Icon = item.icon;
          return (
            <NavLink key={item.to} to={item.to} end={item.end} className={linkClass}>
              <Icon className="h-4 w-4" aria-hidden="true" />
              <span>{t(item.labelKey)}</span>
            </NavLink>
          );
        })}
      </nav>
    </aside>
  );
}
