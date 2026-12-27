import { useEffect, useMemo, useRef, useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { Link, useLocation, useNavigate } from "react-router";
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
import { getCookie, setCookie } from "../../lib/cookies";
import { useAuth } from "./AuthProvider";

const LOGIN_USERNAME_COOKIE = "login_username";

interface LoginFormValues {
  username: string;
  password: string;
  rememberMe: boolean;
}

export function LoginPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const location = useLocation();
  const { setUser } = useAuth();
  const { pushMessage } = useFlashMessages();
  const [formError, setFormError] = useState<string | null>(null);
  const [recovering, setRecovering] = useState(false);
  const passwordInputRef = useRef<HTMLInputElement | null>(null);
  const usernameInputRef = useRef<HTMLInputElement | null>(null);

  const rememberedUsername = useMemo(() => getCookie(LOGIN_USERNAME_COOKIE) ?? "", []);

  const schema = useMemo(
    () =>
      z.object({
        username: z.string().trim().min(1, t("validation.required")),
        password: z.string().min(1, t("validation.required")),
        rememberMe: z.boolean(),
      }),
    [t],
  );

  const {
    register,
    handleSubmit,
    getValues,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      username: rememberedUsername,
      password: "",
      rememberMe: false,
    },
  });

  useEffect(() => {
    if (rememberedUsername) {
      passwordInputRef.current?.focus();
    } else {
      usernameInputRef.current?.focus();
    }
  }, [rememberedUsername]);

  const usernameField = register("username");
  const passwordField = register("password");

  const onSubmit = async (values: LoginFormValues) => {
    setFormError(null);
    setCookie(LOGIN_USERNAME_COOKIE, values.username.trim(), 30);

    try {
      const { data, error } = await apiClient.POST("/api/auth/login", {
        body: {
          username: values.username.trim(),
          password: values.password,
          rememberMe: values.rememberMe,
        },
      });
      if (error || !data) {
        const apiError = extractApiError(error, t("messages.unexpectedError"));
        setFormError(apiError.message);
        return;
      }
      setUser(data);
      const from = (location.state as { from?: { pathname?: string } } | null)?.from?.pathname;
      navigate(from && from !== "/login" ? from : "/", { replace: true });
    } catch {
      setFormError(t("messages.unexpectedError"));
    }
  };

  const handlePasswordRecovery = async () => {
    setFormError(null);
    const username = getValues("username").trim();
    if (!username) {
      setError("username", {
        type: "manual",
        message: t("auth.login.forgotPasswordUsernameRequired"),
      });
      usernameInputRef.current?.focus();
      return;
    }

    setRecovering(true);
    try {
      const { data, error } = await apiClient.POST("/api/auth/password-recovery", {
        body: { username },
      });
      if (error || !data) {
        const apiError = extractApiError(error, t("messages.unexpectedError"));
        setFormError(apiError.message);
        return;
      }
      pushMessage("info", data.message);
    } catch {
      setFormError(t("messages.unexpectedError"));
    } finally {
      setRecovering(false);
    }
  };

  return (
    <AppLayout>
      <div className="mx-auto max-w-sm py-8">
        <Card>
          <CardHeader className="text-center">
            <CardTitle>{t("auth.login.heading")}</CardTitle>
            <CardDescription>{t("auth.login.title")}</CardDescription>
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
                <Label htmlFor="login-username">{t("user.username")}</Label>
                <Input
                  id="login-username"
                  autoComplete="username"
                  {...usernameField}
                  ref={(el) => {
                    usernameField.ref(el);
                    usernameInputRef.current = el;
                  }}
                />
                {errors.username && (
                  <p className="text-xs text-red-600">{errors.username.message}</p>
                )}
              </div>

              <div className="space-y-1">
                <Label htmlFor="login-password">{t("user.password")}</Label>
                <Input
                  id="login-password"
                  type="password"
                  autoComplete="current-password"
                  {...passwordField}
                  ref={(el) => {
                    passwordField.ref(el);
                    passwordInputRef.current = el;
                  }}
                />
                {errors.password && (
                  <p className="text-xs text-red-600">{errors.password.message}</p>
                )}
              </div>

              <label className="flex items-center gap-2 text-sm text-slate-700">
                <input
                  type="checkbox"
                  className="h-4 w-4 rounded border-slate-300 text-sky-700 focus:ring-sky-600"
                  {...register("rememberMe")}
                />
                <span>{t("auth.login.rememberMe")}</span>
              </label>

              <Button type="submit" className="w-full" disabled={isSubmitting}>
                {t("button.login")}
              </Button>
            </form>

            <div className="mt-5 flex flex-col gap-2 border-t border-slate-100 pt-4 text-center text-sm">
              <button
                type="button"
                disabled={recovering}
                onClick={() => void handlePasswordRecovery()}
                className="text-sky-700 hover:text-sky-900 hover:underline disabled:opacity-50"
              >
                {t("auth.login.forgotPassword")}
              </button>
              <Link to="/signup" className="text-slate-600 hover:text-slate-900 hover:underline">
                {t("auth.login.signupLink")}
              </Link>
            </div>
          </CardContent>
        </Card>
      </div>
    </AppLayout>
  );
}
