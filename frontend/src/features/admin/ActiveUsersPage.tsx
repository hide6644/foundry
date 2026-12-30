import { useQuery } from "@tanstack/react-query";
import { Mail, RefreshCw } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { apiClient } from "../../api/client";
import { queryKeys } from "../../api/queryKeys";
import type { ActiveUsersData } from "../../api/types";
import { ConflictAlert } from "../../components/common/ConflictAlert";
import { AppLayout } from "../../components/layout/AppLayout";
import { Badge } from "../../components/ui/Badge";
import { Button, buttonVariants } from "../../components/ui/Button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "../../components/ui/Card";

export function ActiveUsersPage() {
  const { t } = useTranslation();

  const { data, isLoading, isError, isFetching, refetch } = useQuery<ActiveUsersData>({
    queryKey: queryKeys.admin.activeUsers,
    queryFn: async () => {
      const { data: result, error } = await apiClient.GET("/api/admin/active-users");
      if (error || !result) {
        throw new Error(t("messages.unexpectedError"));
      }
      return result;
    },
  });

  const users = data?.users ?? [];

  return (
    <AppLayout showAdminSidebar title={t("screens.activeUsers.title")}>
      <Card>
        <CardHeader>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <CardTitle>{t("screens.activeUsers.title")}</CardTitle>
              <CardDescription>{t("screens.activeUsers.description")}</CardDescription>
            </div>
            <div className="flex items-center gap-2">
              <Badge variant="info">
                {t("screens.activeUsers.count", { count: data?.count ?? 0 })}
              </Badge>
              <Button
                variant="outline"
                size="sm"
                disabled={isFetching}
                onClick={() => void refetch()}
              >
                <RefreshCw
                  className={`h-4 w-4 ${isFetching ? "animate-spin" : ""}`}
                  aria-hidden="true"
                />
                <span>{t("button.refresh")}</span>
              </Button>
            </div>
          </div>
        </CardHeader>
        <CardContent className="space-y-4">
          {isError ? (
            <ConflictAlert message={t("messages.unexpectedError")} />
          ) : isLoading ? (
            <p className="text-sm text-slate-500">{t("app.loading")}</p>
          ) : users.length === 0 ? (
            <p className="text-sm text-slate-500">{t("screens.activeUsers.empty")}</p>
          ) : (
            <div className="overflow-x-auto rounded-md border border-slate-200">
              <table className="min-w-full divide-y divide-slate-200 text-sm">
                <thead className="bg-slate-50">
                  <tr>
                    <th className="px-4 py-2.5 text-left font-semibold text-slate-700">
                      {t("user.username")}
                    </th>
                    <th className="px-4 py-2.5 text-left font-semibold text-slate-700">
                      {t("user.email")}
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 bg-white">
                  {users.map((entry) => (
                    <tr key={entry.username}>
                      <td className="px-4 py-2.5 font-medium text-slate-900">{entry.username}</td>
                      <td className="px-4 py-2.5 text-slate-700">
                        {entry.email && (
                          <a
                            href={`mailto:${entry.email}`}
                            className="inline-flex items-center gap-1.5 text-sky-700 hover:underline"
                          >
                            <Mail className="h-3.5 w-3.5" aria-hidden="true" />
                            <span>{entry.email}</span>
                          </a>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <div>
            <Link to="/admin" className={buttonVariants({ variant: "outline", size: "sm" })}>
              {t("button.back")}
            </Link>
          </div>
        </CardContent>
      </Card>
    </AppLayout>
  );
}
