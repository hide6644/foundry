import { lazy, Suspense } from "react";
import { useTranslation } from "react-i18next";
import { Route, Routes } from "react-router";
import { LoginPage } from "../features/auth/LoginPage";
import { AdminRoute, GuestRoute, ProtectedRoute } from "../features/auth/RouteGuards";
import { ForbiddenPage, NotFoundPage, ServerErrorPage } from "../features/error/ErrorPage";

const SignupPage = lazy(() =>
  import("../features/auth/SignupPage").then((m) => ({ default: m.SignupPage })),
);
const SignupVerifyPage = lazy(() =>
  import("../features/auth/SignupVerifyPage").then((m) => ({ default: m.SignupVerifyPage })),
);
const PasswordResetPage = lazy(() =>
  import("../features/auth/PasswordResetPage").then((m) => ({ default: m.PasswordResetPage })),
);
const TopPage = lazy(() =>
  import("../features/profile/TopPage").then((m) => ({ default: m.TopPage })),
);
const ProfileEditPage = lazy(() =>
  import("../features/profile/ProfileEditPage").then((m) => ({ default: m.ProfileEditPage })),
);
const PasswordChangePage = lazy(() =>
  import("../features/profile/PasswordChangePage").then((m) => ({ default: m.PasswordChangePage })),
);
const AdminTopPage = lazy(() =>
  import("../features/admin/AdminTopPage").then((m) => ({ default: m.AdminTopPage })),
);
const ActiveUsersPage = lazy(() =>
  import("../features/admin/ActiveUsersPage").then((m) => ({ default: m.ActiveUsersPage })),
);
const AdminMasterTopPage = lazy(() =>
  import("../features/admin/AdminMasterTopPage").then((m) => ({ default: m.AdminMasterTopPage })),
);
const UsersListPage = lazy(() =>
  import("../features/admin/UsersListPage").then((m) => ({ default: m.UsersListPage })),
);
const UserFormPage = lazy(() =>
  import("../features/admin/UserFormPage").then((m) => ({ default: m.UserFormPage })),
);
const UserImportPage = lazy(() =>
  import("../features/admin/UserImportPage").then((m) => ({ default: m.UserImportPage })),
);

function RouteLoadingFallback() {
  const { t } = useTranslation();
  return (
    <div className="flex min-h-[40vh] items-center justify-center p-8 text-sm text-slate-500">
      {t("app.loading")}
    </div>
  );
}

export function AppRoutes() {
  return (
    <Suspense fallback={<RouteLoadingFallback />}>
      <Routes>
        {/* Guest routes */}
        <Route element={<GuestRoute />}>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/signup" element={<SignupPage />} />
        </Route>

        {/* Public token routes */}
        <Route path="/signup/verify" element={<SignupVerifyPage />} />
        <Route path="/password-reset" element={<PasswordResetPage />} />

        {/* Authenticated user routes */}
        <Route element={<ProtectedRoute />}>
          <Route path="/" element={<TopPage />} />
          <Route path="/profile" element={<ProfileEditPage />} />
          <Route path="/profile/password" element={<PasswordChangePage />} />
        </Route>

        {/* Admin routes */}
        <Route element={<AdminRoute />}>
          <Route path="/admin" element={<AdminTopPage />} />
          <Route path="/admin/active-users" element={<ActiveUsersPage />} />
          <Route path="/admin/master" element={<AdminMasterTopPage />} />
          <Route path="/admin/master/users" element={<UsersListPage />} />
          <Route path="/admin/master/users/new" element={<UserFormPage key="new" />} />
          <Route path="/admin/master/users/:id" element={<UserFormPage key="edit" />} />
          <Route path="/admin/master/users/import" element={<UserImportPage />} />
        </Route>

        {/* Error pages */}
        <Route path="/403" element={<ForbiddenPage />} />
        <Route path="/404" element={<NotFoundPage />} />
        <Route path="/500" element={<ServerErrorPage />} />
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </Suspense>
  );
}
