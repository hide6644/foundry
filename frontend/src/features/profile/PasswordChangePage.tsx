import { useMemo, useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { Link, useNavigate } from "react-router";
import { z } from "zod";
import { apiClient } from "../../api/client";
import { extractApiError } from "../../api/types";
import { ConflictAlert } from "../../components/common/ConflictAlert";
import { useFlashMessages } from "../../components/common/FlashMessageContext";
import { FormField, getFormFieldAria } from "../../components/common/FormField";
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
    <AppLayout title={t("auth.passwordChange.title")}>
      <div className="mx-auto max-w-md">
        <Card>
          <CardHeader>
            <CardTitle>{t("auth.passwordChange.heading")}</CardTitle>
            <CardDescription>{t("auth.passwordChange.description")}</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
              <ConflictAlert message={formError} />

              <FormField htmlFor="change-username" label={t("user.username")}>
                <Input id="change-username" value={user?.username ?? ""} readOnly disabled />
              </FormField>

              <FormField
                htmlFor="change-current-password"
                label={t("auth.passwordChange.currentPassword")}
                required
                error={errors.currentPassword?.message}
              >
                <Input
                  id="change-current-password"
                  type="password"
                  autoComplete="current-password"
                  {...getFormFieldAria("change-current-password", errors.currentPassword?.message)}
                  {...register("currentPassword")}
                />
              </FormField>

              <FormField
                htmlFor="change-new-password"
                label={t("auth.passwordChange.newPassword")}
                required
                error={errors.newPassword?.message}
              >
                <Input
                  id="change-new-password"
                  type="password"
                  autoComplete="new-password"
                  {...getFormFieldAria("change-new-password", errors.newPassword?.message)}
                  {...register("newPassword")}
                />
              </FormField>

              <FormField
                htmlFor="change-confirm-password"
                label={t("auth.passwordChange.confirmPassword")}
                required
                error={errors.confirmPassword?.message}
              >
                <Input
                  id="change-confirm-password"
                  type="password"
                  autoComplete="new-password"
                  {...getFormFieldAria("change-confirm-password", errors.confirmPassword?.message)}
                  {...register("confirmPassword")}
                />
              </FormField>

              <div className="flex flex-wrap items-center gap-2 pt-2">
                <Button type="submit" loading={isSubmitting}>
                  {t("button.update")}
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
