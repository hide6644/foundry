import { Activity, Database, Users } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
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

  return (
    <AppLayout showAdminSidebar>
      <div className="space-y-6">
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
