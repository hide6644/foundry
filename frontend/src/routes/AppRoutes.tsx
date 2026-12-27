import { Route, Routes } from "react-router";
import { ActiveUsersPage } from "../features/admin/ActiveUsersPage";
import { AdminMasterTopPage } from "../features/admin/AdminMasterTopPage";
import { AdminTopPage } from "../features/admin/AdminTopPage";
import { UserFormPage } from "../features/admin/UserFormPage";
import { UserImportPage } from "../features/admin/UserImportPage";
import { UsersListPage } from "../features/admin/UsersListPage";
import { LoginPage } from "../features/auth/LoginPage";
import { PasswordResetPage } from "../features/auth/PasswordResetPage";
import {
  AdminRoute,
  GuestRoute,
  ProtectedRoute,
} from "../features/auth/RouteGuards";
import { SignupPage } from "../features/auth/SignupPage";
import { SignupVerifyPage } from "../features/auth/SignupVerifyPage";
import {
  ForbiddenPage,
  NotFoundPage,
  ServerErrorPage,
} from "../features/error/ErrorPage";
import { PasswordChangePage } from "../features/profile/PasswordChangePage";
import { ProfileEditPage } from "../features/profile/ProfileEditPage";
import { TopPage } from "../features/profile/TopPage";

export function AppRoutes() {
  return (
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
        <Route path="/admin/master/users/new" element={<UserFormPage />} />
        <Route path="/admin/master/users/:id" element={<UserFormPage />} />
        <Route path="/admin/master/users/import" element={<UserImportPage />} />
      </Route>

      {/* Error pages */}
      <Route path="/403" element={<ForbiddenPage />} />
      <Route path="/404" element={<NotFoundPage />} />
      <Route path="/500" element={<ServerErrorPage />} />
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
}
