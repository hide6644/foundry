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
import { LocalizedNameFields } from "../../components/common/LocalizedNameFields";
import { AppLayout } from "../../components/layout/AppLayout";
import { Button, buttonVariants } from "../../components/ui/Button";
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
  confirmPasswordSchema,
  emailSchema,
  firstNameSchema,
  lastNameSchema,
  passwordSchema,
  usernameSchema,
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
          username: usernameSchema(t),
          password: passwordSchema(t),
          confirmPassword: confirmPasswordSchema(t),
          firstName: firstNameSchema(t),
          lastName: lastNameSchema(t),
          email: emailSchema(t),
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
    <AppLayout title={t("auth.signup.title")}>
      <div className="mx-auto max-w-2xl">
        <Card>
          <CardHeader>
            <CardTitle>{t("auth.signup.heading")}</CardTitle>
            <CardDescription>{t("auth.signup.description")}</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
              <ConflictAlert message={formError} />

              <FormField
                htmlFor="signup-username"
                label={t("user.username")}
                required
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
                  required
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
                  required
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

              <LocalizedNameFields idPrefix="signup" register={register} errors={errors} />

              <FormField
                htmlFor="signup-email"
                label={t("user.email")}
                required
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
                <Button type="submit" loading={isSubmitting}>
                  {t("button.signUp")}
                </Button>
                <Button type="button" variant="outline" onClick={() => reset()}>
                  {t("button.reset")}
                </Button>
                <Link to="/login" className={buttonVariants({ variant: "ghost" })}>
                  {t("button.cancel")}
                </Link>
              </div>
            </form>
          </CardContent>
        </Card>
      </div>
    </AppLayout>
  );
}
