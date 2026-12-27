import { useMemo, useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { Link, useNavigate } from "react-router";
import { z } from "zod";
import { apiClient } from "../../api/client";
import { extractApiError } from "../../api/types";
import { useFlashMessages } from "../../components/common/FlashMessageContext";
import { AppLayout } from "../../components/layout/AppLayout";
import { Button } from "../../components/ui/Button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "../../components/ui/Card";
import { Input } from "../../components/ui/Input";
import { Label } from "../../components/ui/Label";
import { applyApiFieldErrors, PASSWORD_MIN_LENGTH } from "../../lib/validation";
import { useAuth } from "../auth/AuthProvider";

interface PasswordChangeFormValues {
  currentPassword: string;
  newPassword: string;
  confirmPassword: string;
}

const PASSWORD_FIELDS = ["currentPassword", "newPassword", "confirmPassword"] as const;

export function PasswordChangePage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const { user, refreshUser } = useAuth();
  const { pushMessage } = useFlashMessages();
  const [formError, setFormError] = useState<string | null>(null);

  const schema = useMemo(
    () =>
      z
        .object({
          currentPassword: z
            .string()
            .min(1, t("validation.required"))
            .max(80, t("validation.maxLength", { max: 80 })),
          newPassword: z
            .string()
            .min(PASSWORD_MIN_LENGTH, t("validation.minLength", { min: PASSWORD_MIN_LENGTH }))
            .max(80, t("validation.maxLength", { max: 80 })),
          confirmPassword: z
            .string()
            .min(1, t("validation.required"))
            .max(80, t("validation.maxLength", { max: 80 })),
        })
        .refine((vals) => vals.newPassword === vals.confirmPassword, {
          message: t("validation.passwordMismatch"),
          path: ["confirmPassword"],
        }),
    [t],
  );

  const {
    register,
    handleSubmit,
    setError,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<PasswordChangeFormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      currentPassword: "",
      newPassword: "",
      confirmPassword: "",
    },
  });

  const onSubmit = async (values: PasswordChangeFormValues) => {
    setFormError(null);
    try {
      const { data, error } = await apiClient.PUT("/api/me/password", {
        body: {
          currentPassword: values.currentPassword,
          newPassword: values.newPassword,
          confirmPassword: values.confirmPassword,
        },
      });
      if (error || !data) {
        const apiError = extractApiError(error, t("messages.unexpectedError"));
        const mapped = applyApiFieldErrors(apiError, setError, PASSWORD_FIELDS);
        if (!mapped) {
          setFormError(apiError.message);
        }
        return;
      }
      await refreshUser();
      pushMessage("success", data.message);
      navigate("/profile", { replace: true });
    } catch {
      setFormError(t("messages.unexpectedError"));
    }
  };

  return (
    <AppLayout>
      <div className="mx-auto max-w-md">
        <Card>
          <CardHeader>
            <CardTitle>{t("auth.passwordChange.heading")}</CardTitle>
            <CardDescription>{t("auth.passwordChange.description")}</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
              {formError && (
                <div
                  role="alert"
                  className="rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-800"
                >
                  {formError}
                </div>
              )}

              <div className="space-y-1">
                <Label htmlFor="change-username">{t("user.username")}</Label>
                <Input id="change-username" value={user?.username ?? ""} readOnly disabled />
              </div>

              <div className="space-y-1">
                <Label htmlFor="change-current-password">
                  {t("auth.passwordChange.currentPassword")}
                </Label>
                <Input
                  id="change-current-password"
                  type="password"
                  autoComplete="current-password"
                  {...register("currentPassword")}
                />
                {errors.currentPassword && (
                  <p className="text-xs text-red-600">{errors.currentPassword.message}</p>
                )}
              </div>

              <div className="space-y-1">
                <Label htmlFor="change-new-password">
                  {t("auth.passwordChange.newPassword")}
                </Label>
                <Input
                  id="change-new-password"
                  type="password"
                  autoComplete="new-password"
                  {...register("newPassword")}
                />
                {errors.newPassword && (
                  <p className="text-xs text-red-600">{errors.newPassword.message}</p>
                )}
              </div>

              <div className="space-y-1">
                <Label htmlFor="change-confirm-password">
                  {t("auth.passwordChange.confirmPassword")}
                </Label>
                <Input
                  id="change-confirm-password"
                  type="password"
                  autoComplete="new-password"
                  {...register("confirmPassword")}
                />
                {errors.confirmPassword && (
                  <p className="text-xs text-red-600">{errors.confirmPassword.message}</p>
                )}
              </div>

              <div className="flex flex-wrap items-center gap-2 pt-2">
                <Button type="submit" disabled={isSubmitting}>
                  {t("button.edit")}
                </Button>
                <Button type="button" variant="outline" onClick={() => reset()}>
                  {t("button.reset")}
                </Button>
                <Link to="/profile">
                  <Button type="button" variant="ghost">
                    {t("button.cancel")}
                  </Button>
                </Link>
              </div>
            </form>
          </CardContent>
        </Card>
      </div>
    </AppLayout>
  );
}
