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
                <ConflictAlert message={formError} />

                <FormField
                  htmlFor="signup-username"
                  label={t("user.username")}
                  error={errors.username?.message}
                >
                  <Input
                    id="signup-username"
                    autoComplete="username"
                    {...getFormFieldAria("signup-username", errors.username?.message)}
                    {...register("username")}
                  />
                </FormField>

                <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                  <FormField
                    htmlFor="signup-password"
                    label={t("user.password")}
                    error={errors.password?.message}
                  >
                    <Input
                      id="signup-password"
                      type="password"
                      autoComplete="new-password"
                      {...getFormFieldAria("signup-password", errors.password?.message)}
                      {...register("password")}
                    />
                  </FormField>
                  <FormField
                    htmlFor="signup-confirm-password"
                    label={t("user.confirmPassword")}
                    error={errors.confirmPassword?.message}
                  >
                    <Input
                      id="signup-confirm-password"
                      type="password"
                      autoComplete="new-password"
                      {...getFormFieldAria(
                        "signup-confirm-password",
                        errors.confirmPassword?.message,
                      )}
                      {...register("confirmPassword")}
                    />
                  </FormField>
                </div>

                <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                  <FormField
                    htmlFor="signup-first-name"
                    label={t("user.firstName")}
                    error={errors.firstName?.message}
                  >
                    <Input
                      id="signup-first-name"
                      {...getFormFieldAria("signup-first-name", errors.firstName?.message)}
                      {...register("firstName")}
                    />
                  </FormField>
                  <FormField
                    htmlFor="signup-last-name"
                    label={t("user.lastName")}
                    error={errors.lastName?.message}
                  >
                    <Input
                      id="signup-last-name"
                      {...getFormFieldAria("signup-last-name", errors.lastName?.message)}
                      {...register("lastName")}
                    />
                  </FormField>
                </div>

                <FormField
                  htmlFor="signup-email"
                  label={t("user.email")}
                  error={errors.email?.message}
                >
                  <Input
                    id="signup-email"
                    type="email"
                    {...getFormFieldAria("signup-email", errors.email?.message)}
                    {...register("email")}
                  />
                </FormField>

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
