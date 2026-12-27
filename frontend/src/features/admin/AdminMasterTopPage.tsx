import { Upload, Users } from "lucide-react";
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

export function AdminMasterTopPage() {
  const { t } = useTranslation();

  return (
    <AppLayout showAdminSidebar title={t("screens.adminMaster.title")}>
      <Card>
        <CardHeader>
          <CardTitle>{t("screens.adminMaster.title")}</CardTitle>
          <CardDescription>{t("screens.adminMaster.description")}</CardDescription>
        </CardHeader>
        <CardContent>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Link
              to="/admin/master/users"
              className="flex items-start gap-3 rounded-lg border border-slate-200 p-4 transition-colors hover:border-sky-300 hover:bg-sky-50/40"
            >
              <Users className="mt-0.5 h-5 w-5 text-sky-700" aria-hidden="true" />
              <div>
                <h3 className="font-semibold text-slate-900">{t("nav.users")}</h3>
                <p className="mt-1 text-xs text-slate-600">{t("screens.adminUsers.description")}</p>
              </div>
            </Link>
            <Link
              to="/admin/master/users/import"
              className="flex items-start gap-3 rounded-lg border border-slate-200 p-4 transition-colors hover:border-sky-300 hover:bg-sky-50/40"
            >
              <Upload className="mt-0.5 h-5 w-5 text-sky-700" aria-hidden="true" />
              <div>
                <h3 className="font-semibold text-slate-900">
                  {t("screens.adminUserImport.title")}
                </h3>
                <p className="mt-1 text-xs text-slate-600">
                  {t("screens.adminUserImport.description")}
                </p>
              </div>
            </Link>
          </div>
        </CardContent>
      </Card>
    </AppLayout>
  );
}
