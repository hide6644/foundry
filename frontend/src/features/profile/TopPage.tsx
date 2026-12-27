import { Shield, User as UserIcon, Users, Activity } from "lucide-react";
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
import { useAuth } from "../auth/AuthProvider";

export function TopPage() {
  const { t } = useTranslation();
  const { user, isAdmin } = useAuth();

  return (
    <AppLayout>
      <div className="space-y-6">
        <Card>
          <CardHeader>
            <CardTitle>{t("screens.top.title")}</CardTitle>
            <CardDescription>
              {t("screens.top.welcome", {
                name: user?.firstName ?? user?.username ?? "",
              })}
            </CardDescription>
          </CardHeader>
          <CardContent>
            <p className="text-sm text-slate-600">{t("screens.top.description")}</p>
          </CardContent>
        </Card>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <Link
            to="/profile"
            className="flex items-start gap-3 rounded-lg border border-slate-200 bg-white p-5 shadow-sm transition-colors hover:border-sky-300 hover:bg-sky-50/40"
          >
            <UserIcon className="mt-0.5 h-5 w-5 text-sky-700" aria-hidden="true" />
            <div>
              <h3 className="font-semibold text-slate-900">{t("nav.profile")}</h3>
              <p className="mt-1 text-xs text-slate-600">{t("screens.profile.description")}</p>
            </div>
          </Link>

          {isAdmin && (
            <>
              <Link
                to="/admin/master/users"
                className="flex items-start gap-3 rounded-lg border border-slate-200 bg-white p-5 shadow-sm transition-colors hover:border-sky-300 hover:bg-sky-50/40"
              >
                <Users className="mt-0.5 h-5 w-5 text-sky-700" aria-hidden="true" />
                <div>
                  <h3 className="font-semibold text-slate-900">{t("nav.users")}</h3>
                  <p className="mt-1 text-xs text-slate-600">
                    {t("screens.adminUsers.description")}
                  </p>
                </div>
              </Link>
              <Link
                to="/admin/active-users"
                className="flex items-start gap-3 rounded-lg border border-slate-200 bg-white p-5 shadow-sm transition-colors hover:border-sky-300 hover:bg-sky-50/40"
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
                to="/admin"
                className="flex items-start gap-3 rounded-lg border border-slate-200 bg-white p-5 shadow-sm transition-colors hover:border-sky-300 hover:bg-sky-50/40"
              >
                <Shield className="mt-0.5 h-5 w-5 text-sky-700" aria-hidden="true" />
                <div>
                  <h3 className="font-semibold text-slate-900">{t("nav.admin")}</h3>
                  <p className="mt-1 text-xs text-slate-600">
                    {t("screens.adminTop.description")}
                  </p>
                </div>
              </Link>
            </>
          )}
        </div>
      </div>
    </AppLayout>
  );
}
