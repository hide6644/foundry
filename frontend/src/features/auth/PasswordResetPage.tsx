import { useEffect, useMemo, useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { Link, useNavigate, useSearchParams } from "react-router";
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

interface PasswordResetFormValues {
  newPassword: string;
  confirmPassword: string;
}

const RESET_FIELDS = ["newPassword", "confirmPassword"] as const;

export function PasswordResetPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const { pushMessage } = useFlashMessages();
  const username = searchParams.get("username")?.trim() ?? "";
  const token = searchParams.get("token")?.trim() ?? "";

  const [validating, setValidating] = useState(true);
  const [formError, setFormError] = useState<string | null>(null);

  useEffect(() => {
    if (!username || !token) {
      pushMessage("error", t("auth.passwordReset.invalidToken"));
      navigate("/login", { replace: true });
      return;
    }

    let active = true;
    apiClient
      .GET("/api/auth/password-reset/validate", {
        params: { query: { username, token } },
      })
      .then(({ data, error }) => {
        if (!active) {
          return;
        }
        if (error || !data?.valid) {
          const apiError = extractApiError(error, t("auth.passwordReset.invalidToken"));
          pushMessage("error", apiError.message);
          navigate("/login", { replace: true });
          return;
        }
        setValidating(false);
      })
      .catch(() => {
        if (!active) {
          return;
        }
        pushMessage("error", t("auth.passwordReset.invalidToken"));
        navigate("/login", { replace: true });
      });

    return () => {
      active = false;
    };
  }, [navigate, pushMessage, t, token, username]);

  const schema = useMemo(
    () =>
      z
        .object({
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
    formState: { errors, isSubmitting },
  } = useForm<PasswordResetFormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      newPassword: "",
      confirmPassword: "",
    },
  });

  const onSubmit = async (values: PasswordResetFormValues) => {
    setFormError(null);
    try {
      const { data, error } = await apiClient.POST("/api/auth/password-reset", {
        body: {
          username,
          token,
          newPassword: values.newPassword,
          confirmPassword: values.confirmPassword,
        },
      });
      if (error || !data) {
        const apiError = extractApiError(error, t("messages.unexpectedError"));
        const mapped = applyApiFieldErrors(apiError, setError, RESET_FIELDS);
        if (!mapped) {
          setFormError(apiError.message);
        }
        return;
      }
      pushMessage("success", data.message);
      navigate("/login", { replace: true });
    } catch {
      setFormError(t("messages.unexpectedError"));
    }
  };

  if (validating) {
    return (
      <AppLayout title={t("auth.passwordReset.title")}>
        <div className="mx-auto max-w-md py-12">
          <Card>
            <CardHeader>
              <CardTitle>{t("auth.passwordReset.heading")}</CardTitle>
            </CardHeader>
            <CardContent>
              <p className="text-sm text-slate-600">{t("app.loading")}</p>
            </CardContent>
          </Card>
        </div>
      </AppLayout>
    );
  }

  return (
    <AppLayout title={t("auth.passwordReset.title")}>
      <div className="mx-auto max-w-md py-8">
        <Card>
          <CardHeader>
            <CardTitle>{t("auth.passwordReset.heading")}</CardTitle>
            <CardDescription>{t("auth.passwordReset.description")}</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
              <ConflictAlert message={formError} />

              <FormField htmlFor="reset-username" label={t("user.username")}>
                <Input id="reset-username" value={username} readOnly disabled />
              </FormField>

              <FormField
                htmlFor="reset-new-password"
                label={t("auth.passwordChange.newPassword")}
                required
                error={errors.newPassword?.message}
              >
                <Input
                  id="reset-new-password"
                  type="password"
                  autoComplete="new-password"
                  {...getFormFieldAria("reset-new-password", errors.newPassword?.message)}
                  {...register("newPassword")}
                />
              </FormField>

              <FormField
                htmlFor="reset-confirm-password"
                label={t("auth.passwordChange.confirmPassword")}
                required
                error={errors.confirmPassword?.message}
              >
                <Input
                  id="reset-confirm-password"
                  type="password"
                  autoComplete="new-password"
                  {...getFormFieldAria("reset-confirm-password", errors.confirmPassword?.message)}
                  {...register("confirmPassword")}
                />
              </FormField>

              <div className="flex items-center gap-2 pt-2">
                <Button type="submit" loading={isSubmitting}>
                  {t("button.update")}
                </Button>
                <Link to="/login">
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
