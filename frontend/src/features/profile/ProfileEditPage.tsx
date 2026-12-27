import { useEffect, useMemo, useState } from "react";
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
import { applyApiFieldErrors, EMAIL_MAX_LENGTH } from "../../lib/validation";
import { useAuth } from "../auth/AuthProvider";

interface ProfileFormValues {
  firstName: string;
  lastName?: string;
  email: string;
}

const PROFILE_FIELDS = ["firstName", "lastName", "email"] as const;

export function ProfileEditPage() {
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const { user, setUser, refreshUser } = useAuth();
  const { pushMessage } = useFlashMessages();
  const [formError, setFormError] = useState<string | null>(null);
  const [hasConflict, setHasConflict] = useState(false);
  const isJapanese = i18n.language === "ja";

  const schema = useMemo(
    () =>
      z.object({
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
      }),
    [t],
  );

  const {
    register,
    handleSubmit,
    setError,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<ProfileFormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      firstName: user?.firstName ?? "",
      lastName: user?.lastName ?? "",
      email: user?.email ?? "",
    },
  });

  useEffect(() => {
    if (user) {
      reset({
        firstName: user.firstName,
        lastName: user.lastName ?? "",
        email: user.email,
      });
    }
  }, [reset, user]);

  const onSubmit = async (values: ProfileFormValues) => {
    if (!user) {
      return;
    }
    setFormError(null);
    setHasConflict(false);

    try {
      const { data, error } = await apiClient.PUT("/api/me", {
        body: {
          firstName: values.firstName.trim(),
          lastName: values.lastName?.trim() || undefined,
          email: values.email.trim(),
          version: user.version,
        },
      });
      if (error || !data) {
        const apiError = extractApiError(error, t("messages.unexpectedError"));
        if (apiError.code === "OPTIMISTIC_LOCK_CONFLICT") {
          setHasConflict(true);
          setFormError(apiError.message);
          return;
        }
        const mapped = applyApiFieldErrors(apiError, setError, PROFILE_FIELDS);
        if (!mapped) {
          setFormError(apiError.message);
        }
        return;
      }
      setUser(data);
      pushMessage("success", t("screens.profile.updated"));
      navigate("/", { replace: true });
    } catch {
      setFormError(t("messages.unexpectedError"));
    }
  };

  const firstNameField = (
    <FormField
      htmlFor="profile-first-name"
      label={t("user.firstName")}
      required
      error={errors.firstName?.message}
    >
      <Input
        id="profile-first-name"
        {...getFormFieldAria("profile-first-name", errors.firstName?.message)}
        {...register("firstName")}
      />
    </FormField>
  );

  const lastNameField = (
    <FormField
      htmlFor="profile-last-name"
      label={t("user.lastName")}
      error={errors.lastName?.message}
    >
      <Input
        id="profile-last-name"
        {...getFormFieldAria("profile-last-name", errors.lastName?.message)}
        {...register("lastName")}
      />
    </FormField>
  );

  return (
    <AppLayout title={t("screens.profile.title")}>
      <div className="mx-auto max-w-2xl">
        <Card>
          <CardHeader>
            <CardTitle>{t("screens.profile.title")}</CardTitle>
            <CardDescription>{t("screens.profile.description")}</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
              <ConflictAlert
                message={formError}
                hasConflict={hasConflict}
                onReload={() => {
                  setHasConflict(false);
                  setFormError(null);
                  void refreshUser();
                }}
              />

              <FormField htmlFor="profile-username" label={t("user.username")}>
                <Input id="profile-username" value={user?.username ?? ""} readOnly disabled />
                <div className="pt-1">
                  <Link
                    to="/profile/password"
                    className="text-sm text-sky-700 hover:text-sky-900 hover:underline"
                  >
                    {t("screens.profile.changePasswordLink")}
                  </Link>
                </div>
              </FormField>

              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                {isJapanese ? (
                  <>
                    {lastNameField}
                    {firstNameField}
                  </>
                ) : (
                  <>
                    {firstNameField}
                    {lastNameField}
                  </>
                )}
              </div>

              <FormField
                htmlFor="profile-email"
                label={t("user.email")}
                required
                error={errors.email?.message}
              >
                <Input
                  id="profile-email"
                  type="email"
                  {...getFormFieldAria("profile-email", errors.email?.message)}
                  {...register("email")}
                />
              </FormField>

              <div className="flex flex-wrap items-center gap-2 pt-2">
                <Button type="submit" loading={isSubmitting}>
                  {t("button.update")}
                </Button>
                <Button
                  type="button"
                  variant="outline"
                  onClick={() =>
                    user &&
                    reset({
                      firstName: user.firstName,
                      lastName: user.lastName ?? "",
                      email: user.email,
                    })
                  }
                >
                  {t("button.reset")}
                </Button>
                <Link to="/">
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
