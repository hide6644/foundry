import { useQuery } from "@tanstack/react-query";
import { Activity, Database, Lock, UserCheck, UserX, Users } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { apiClient } from "../../api/client";
import { queryKeys } from "../../api/queryKeys";
import type { AdminSummary } from "../../api/types";
import { AppLayout } from "../../components/layout/AppLayout";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "../../components/ui/Card";

export function AdminTopPage() {
  const { t } = useTranslation();

  const { data: summary } = useQuery<AdminSummary | null>({
    queryKey: queryKeys.admin.summary,
    queryFn: async () => {
      const { data, error } = await apiClient.GET("/api/admin/summary");
      if (error || !data) {
        return null;
      }
      return data;
    },
  });

  const metricCards = [
    {
      label: t("screens.adminTop.totalUsers"),
      value: summary?.totalUsers ?? "—",
      icon: Users,
      tone: "text-sky-700 bg-sky-50",
      to: "/admin/master/users",
    },
    {
      label: t("screens.adminTop.enabledUsers"),
      value: summary?.enabledUsers ?? "—",
      icon: UserCheck,
      tone: "text-emerald-700 bg-emerald-50",
      to: "/admin/master/users",
    },
    {
      label: t("screens.adminTop.disabledUsers"),
      value: summary?.disabledUsers ?? "—",
      icon: UserX,
      tone: "text-amber-700 bg-amber-50",
      to: "/admin/master/users",
    },
    {
      label: t("screens.adminTop.lockedUsers"),
      value: summary?.lockedUsers ?? "—",
      icon: Lock,
      tone: "text-red-700 bg-red-50",
      to: "/admin/master/users",
    },
    {
      label: t("screens.adminTop.activeUsers"),
      value: summary?.activeUsers ?? "—",
      icon: Activity,
      tone: "text-indigo-700 bg-indigo-50",
      to: "/admin/active-users",
    },
  ];

  return (
    <AppLayout showAdminSidebar title={t("screens.adminTop.title")}>
      <div className="space-y-6">
        <Card>
          <CardHeader>
            <CardTitle>{t("screens.adminTop.summaryTitle")}</CardTitle>
          </CardHeader>
          <CardContent>
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-5">
              {metricCards.map((metric) => {
                const Icon = metric.icon;
                return (
                  <Link
                    key={metric.label}
                    to={metric.to}
                    className="rounded-lg border border-slate-200 bg-white p-3.5 transition-colors hover:border-sky-300 hover:bg-sky-50/40"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-xs font-medium text-slate-600">{metric.label}</span>
                      <span className={`rounded-md p-1.5 ${metric.tone}`}>
                        <Icon className="h-3.5 w-3.5" aria-hidden="true" />
                      </span>
                    </div>
                    <p className="mt-2 text-2xl font-bold tracking-tight text-slate-900">
                      {metric.value}
                    </p>
                  </Link>
                );
              })}
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>{t("screens.adminTop.title")}</CardTitle>
            <CardDescription>{t("screens.adminTop.description")}</CardDescription>
          </CardHeader>
          <CardContent>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <Link
                to="/admin/master"
                className="flex items-start gap-3 rounded-lg border border-slate-200 p-4 transition-colors hover:border-sky-300 hover:bg-sky-50/40"
              >
                <Database className="mt-0.5 h-5 w-5 text-sky-700" aria-hidden="true" />
                <div>
                  <h3 className="font-semibold text-slate-900">{t("nav.master")}</h3>
                  <p className="mt-1 text-xs text-slate-600">
                    {t("screens.adminMaster.description")}
                  </p>
                </div>
              </Link>
              <Link
                to="/admin/active-users"
                className="flex items-start gap-3 rounded-lg border border-slate-200 p-4 transition-colors hover:border-sky-300 hover:bg-sky-50/40"
              >
                <Activity className="mt-0.5 h-5 w-5 text-sky-700" aria-hidden="true" />
                <div>
                  <h3 className="font-semibold text-slate-900">{t("nav.activeUsers")}</h3>
                  <p className="mt-1 text-xs text-slate-600">
                    {t("screens.activeUsers.description")}
                  </p>
                </div>
              </Link>
              <Link
                to="/admin/master/users"
                className="flex items-start gap-3 rounded-lg border border-slate-200 p-4 transition-colors hover:border-sky-300 hover:bg-sky-50/40 sm:col-span-2"
              >
                <Users className="mt-0.5 h-5 w-5 text-sky-700" aria-hidden="true" />
                <div>
                  <h3 className="font-semibold text-slate-900">{t("nav.users")}</h3>
                  <p className="mt-1 text-xs text-slate-600">
                    {t("screens.adminUsers.description")}
                  </p>
                </div>
              </Link>
            </div>
          </CardContent>
        </Card>
      </div>
    </AppLayout>
  );
}
