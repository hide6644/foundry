import { useState } from "react";
import { RefreshCw, Shield, Users, Activity, Database } from "lucide-react";
import { useTranslation } from "react-i18next";
import { NavLink } from "react-router";
import { apiClient } from "../../api/client";
import { extractApiError } from "../../api/types";
import { cn } from "../../lib/utils";
import { useFlashMessages } from "../common/FlashMessageContext";
import { Button } from "../ui/Button";

export function AdminSidebar() {
  const { t } = useTranslation();
  const { pushMessage } = useFlashMessages();
  const [reloading, setReloading] = useState(false);

  const linkClass = ({ isActive }: { isActive: boolean }) =>
    cn(
      "flex items-center gap-2 rounded-md px-3 py-2 text-sm font-medium transition-colors",
      isActive
        ? "bg-sky-100 text-sky-900"
        : "text-slate-700 hover:bg-slate-100 hover:text-slate-900",
    );

  const handleReload = async () => {
    setReloading(true);
    try {
      const { data, error } = await apiClient.POST("/api/admin/reload");
      if (error || !data) {
        const apiError = extractApiError(error, t("messages.unexpectedError"));
        pushMessage("error", apiError.message);
        return;
      }
      pushMessage("success", data.message || t("messages.masterReloaded"));
    } catch {
      pushMessage("error", t("messages.unexpectedError"));
    } finally {
      setReloading(false);
    }
  };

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
        <NavLink to="/admin" end className={linkClass}>
          <Shield className="h-4 w-4" aria-hidden="true" />
          <span>{t("nav.adminTop")}</span>
        </NavLink>
        <NavLink to="/admin/master" end className={linkClass}>
          <Database className="h-4 w-4" aria-hidden="true" />
          <span>{t("nav.master")}</span>
        </NavLink>
        <NavLink to="/admin/master/users" className={linkClass}>
          <Users className="h-4 w-4" aria-hidden="true" />
          <span>{t("nav.users")}</span>
        </NavLink>
        <NavLink to="/admin/active-users" className={linkClass}>
          <Activity className="h-4 w-4" aria-hidden="true" />
          <span>{t("nav.activeUsers")}</span>
        </NavLink>
      </nav>
      <div className="mt-4 border-t border-slate-100 pt-4">
        <Button
          variant="outline"
          size="sm"
          className="w-full justify-start"
          disabled={reloading}
          onClick={() => void handleReload()}
        >
          <RefreshCw
            className={cn("h-4 w-4", reloading && "animate-spin")}
            aria-hidden="true"
          />
          <span>{reloading ? t("nav.reloading") : t("nav.reload")}</span>
        </Button>
      </div>
    </aside>
  );
}
