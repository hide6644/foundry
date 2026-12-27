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
import {
  applyApiFieldErrors,
  EMAIL_MAX_LENGTH,
  PASSWORD_MIN_LENGTH,
  USERNAME_MAX_LENGTH,
  USERNAME_MIN_LENGTH,
  USERNAME_REGEX,
} from "../../lib/validation";

interface SignupFormValues {
  username: string;
  password: string;
  confirmPassword: string;
  firstName: string;
  lastName?: string;
  email: string;
}

const SIGNUP_FIELDS = [
  "username",
  "password",
  "confirmPassword",
  "firstName",
  "lastName",
  "email",
] as const;

export function SignupPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const { pushMessage } = useFlashMessages();
  const [formError, setFormError] = useState<string | null>(null);

  const schema = useMemo(
    () =>
      z
        .object({
          username: z
            .string()
            .trim()
            .min(USERNAME_MIN_LENGTH, t("validation.minLength", { min: USERNAME_MIN_LENGTH }))
            .max(USERNAME_MAX_LENGTH, t("validation.maxLength", { max: USERNAME_MAX_LENGTH }))
            .regex(USERNAME_REGEX, t("validation.usernameFormat")),
          password: z
            .string()
            .min(PASSWORD_MIN_LENGTH, t("validation.minLength", { min: PASSWORD_MIN_LENGTH }))
            .max(80, t("validation.maxLength", { max: 80 })),
          confirmPassword: z
            .string()
            .min(1, t("validation.required"))
            .max(80, t("validation.maxLength", { max: 80 })),
          firstName: z
            .string()
            .trim()
            .min(1, t("validation.required"))
            .max(64, t("validation.maxLength", { max: 64 })),
          lastName: z
            .string()
            .trim()
            .max(64, t("validation.maxLength", { max: 64 }))
            .optional(),
          email: z
            .string()
            .trim()
            .min(1, t("validation.required"))
            .email(t("validation.email"))
            .max(EMAIL_MAX_LENGTH, t("validation.maxLength", { max: EMAIL_MAX_LENGTH })),
        })
        .refine((vals) => vals.password === vals.confirmPassword, {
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
  } = useForm<SignupFormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      username: "",
      password: "",
      confirmPassword: "",
      firstName: "",
      lastName: "",
      email: "",
    },
  });

  const onSubmit = async (values: SignupFormValues) => {
    setFormError(null);
    try {
      const { data, error } = await apiClient.POST("/api/auth/signup", {
        body: {
          username: values.username.trim(),
          password: values.password,
          confirmPassword: values.confirmPassword,
          firstName: values.firstName.trim(),
          lastName: values.lastName?.trim() || undefined,
          email: values.email.trim(),
        },
      });
      if (error || !data) {
        const apiError = extractApiError(error, t("messages.unexpectedError"));
        const mapped = applyApiFieldErrors(apiError, setError, SIGNUP_FIELDS);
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

  return (
    <AppLayout>
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <div className="lg:col-span-4">
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">
            {t("auth.signup.heading")}
          </h1>
          <p className="mt-2 text-sm text-slate-600">{t("auth.signup.description")}</p>
        </div>

        <div className="lg:col-span-8">
          <Card>
            <CardHeader>
              <CardTitle>{t("auth.signup.title")}</CardTitle>
              <CardDescription>{t("auth.signup.description")}</CardDescription>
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
                  <Label htmlFor="signup-username">{t("user.username")}</Label>
                  <Input id="signup-username" autoComplete="username" {...register("username")} />
                  {errors.username && (
                    <p className="text-xs text-red-600">{errors.username.message}</p>
                  )}
                </div>

                <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                  <div className="space-y-1">
                    <Label htmlFor="signup-password">{t("user.password")}</Label>
                    <Input
                      id="signup-password"
                      type="password"
                      autoComplete="new-password"
                      {...register("password")}
                    />
                    {errors.password && (
                      <p className="text-xs text-red-600">{errors.password.message}</p>
                    )}
                  </div>
                  <div className="space-y-1">
                    <Label htmlFor="signup-confirm-password">{t("user.confirmPassword")}</Label>
                    <Input
                      id="signup-confirm-password"
                      type="password"
                      autoComplete="new-password"
                      {...register("confirmPassword")}
                    />
                    {errors.confirmPassword && (
                      <p className="text-xs text-red-600">{errors.confirmPassword.message}</p>
                    )}
                  </div>
                </div>

                <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                  <div className="space-y-1">
                    <Label htmlFor="signup-first-name">{t("user.firstName")}</Label>
                    <Input id="signup-first-name" {...register("firstName")} />
                    {errors.firstName && (
                      <p className="text-xs text-red-600">{errors.firstName.message}</p>
                    )}
                  </div>
                  <div className="space-y-1">
                    <Label htmlFor="signup-last-name">{t("user.lastName")}</Label>
                    <Input id="signup-last-name" {...register("lastName")} />
                    {errors.lastName && (
                      <p className="text-xs text-red-600">{errors.lastName.message}</p>
                    )}
                  </div>
                </div>

                <div className="space-y-1">
                  <Label htmlFor="signup-email">{t("user.email")}</Label>
                  <Input id="signup-email" type="email" {...register("email")} />
                  {errors.email && (
                    <p className="text-xs text-red-600">{errors.email.message}</p>
                  )}
                </div>

                <div className="flex flex-wrap items-center gap-2 pt-2">
                  <Button type="submit" disabled={isSubmitting}>
                    {t("button.add")}
                  </Button>
                  <Button type="button" variant="outline" onClick={() => reset()}>
                    {t("button.reset")}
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
      </div>
    </AppLayout>
  );
}
