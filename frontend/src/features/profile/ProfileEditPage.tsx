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
  emailSchema,
  firstNameSchema,
  lastNameSchema,
} from "../../lib/validation";
import { useAuth } from "../auth/AuthProvider";

interface ProfileFormValues {
  firstName: string;
  lastName?: string;
  email: string;
}

const PROFILE_FIELDS = ["firstName", "lastName", "email"] as const;

export function ProfileEditPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const { user, setUser, refreshUser } = useAuth();
  const { pushMessage } = useFlashMessages();
  const [formError, setFormError] = useState<string | null>(null);
  const [hasConflict, setHasConflict] = useState(false);

  const schema = useMemo(
    () =>
      z.object({
        firstName: firstNameSchema(t),
        lastName: lastNameSchema(t),
        email: emailSchema(t),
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

              <LocalizedNameFields idPrefix="profile" register={register} errors={errors} />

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
                <Link to="/" className={buttonVariants({ variant: "ghost" })}>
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
