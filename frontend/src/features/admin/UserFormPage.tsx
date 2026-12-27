import { useEffect, useMemo, useState } from "react";
import { zodResolver } from "@hookform/resolvers/zod";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Controller, useForm } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { Link, useNavigate, useParams } from "react-router";
import { z } from "zod";
import { apiClient } from "../../api/client";
import { extractApiError, type AuthUser, type RoleOption } from "../../api/types";
import { ConflictAlert } from "../../components/common/ConflictAlert";
import { DateTimePicker } from "../../components/common/DateTimePicker";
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
import { Checkbox } from "../../components/ui/Checkbox";
import { Input } from "../../components/ui/Input";
import {
  applyApiFieldErrors,
  EMAIL_MAX_LENGTH,
  PASSWORD_MIN_LENGTH,
  USERNAME_MAX_LENGTH,
  USERNAME_MIN_LENGTH,
  USERNAME_REGEX,
} from "../../lib/validation";
import { useAuth } from "../auth/AuthProvider";

interface AdminUserFormValues {
  username: string;
  password?: string;
  confirmPassword?: string;
  firstName: string;
  lastName?: string;
  email: string;
  enabled: boolean;
  accountLocked: boolean;
  accountExpiredDate?: string;
  credentialsExpiredDate?: string;
  roles: string[];
}

const ADMIN_USER_FIELDS = [
  "username",
  "password",
  "confirmPassword",
  "firstName",
  "lastName",
  "email",
  "roles",
] as const;

export function UserFormPage() {
  const { id } = useParams<{ id: string }>();
  const isEditMode = Boolean(id);
  const numericId = id ? Number(id) : NaN;

  const { t, i18n } = useTranslation();
  const isJapanese = i18n.language === "ja";
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { user: currentUser, setUser } = useAuth();
  const { pushMessage } = useFlashMessages();
  const [formError, setFormError] = useState<string | null>(null);
  const [hasConflict, setHasConflict] = useState(false);

  const { data: roleOptions = [] } = useQuery<RoleOption[]>({
    queryKey: ["admin", "roles"],
    queryFn: async () => {
      const { data, error } = await apiClient.GET("/api/admin/roles");
      if (error || !data) {
        return [];
      }
      return data;
    },
  });

  const {
    data: existingUser,
    isLoading: isUserLoading,
    refetch: refetchUser,
  } = useQuery<AuthUser>({
    queryKey: ["admin", "users", numericId],
    enabled: isEditMode && Number.isFinite(numericId),
    queryFn: async () => {
      const { data, error, response } = await apiClient.GET("/api/admin/users/{id}", {
        params: { path: { id: numericId } },
      });
      if (response.status === 404) {
        navigate("/404", { replace: true });
        throw new Error("Not found");
      }
      if (error || !data) {
        throw new Error(t("messages.unexpectedError"));
      }
      return data;
    },
  });

  const schema = useMemo(() => {
    const base = z.object({
      username: z
        .string()
        .trim()
        .min(USERNAME_MIN_LENGTH, t("validation.minLength", { min: USERNAME_MIN_LENGTH }))
        .max(USERNAME_MAX_LENGTH, t("validation.maxLength", { max: USERNAME_MAX_LENGTH }))
        .regex(USERNAME_REGEX, t("validation.usernameFormat")),
      password: z.string().optional(),
      confirmPassword: z.string().optional(),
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
      enabled: z.boolean(),
      accountLocked: z.boolean(),
      accountExpiredDate: z.string().optional(),
      credentialsExpiredDate: z.string().optional(),
      roles: z.array(z.string()).min(1, t("validation.selectAtLeastOneRole")),
    });

    if (isEditMode) {
      return base;
    }

    return base.superRefine((vals, ctx) => {
      const password = vals.password ?? "";
      const confirmPassword = vals.confirmPassword ?? "";
      if (password.length < PASSWORD_MIN_LENGTH) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          message: t("validation.minLength", { min: PASSWORD_MIN_LENGTH }),
          path: ["password"],
        });
      } else if (password.length > 80) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          message: t("validation.maxLength", { max: 80 }),
          path: ["password"],
        });
      }
      if (!confirmPassword) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          message: t("validation.required"),
          path: ["confirmPassword"],
        });
      } else if (password !== confirmPassword) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          message: t("validation.passwordMismatch"),
          path: ["confirmPassword"],
        });
      }
    });
  }, [isEditMode, t]);

  const {
    register,
    control,
    handleSubmit,
    setError,
    reset,
    watch,
    setValue,
    formState: { errors, isSubmitting },
  } = useForm<AdminUserFormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      username: "",
      password: "",
      confirmPassword: "",
      firstName: "",
      lastName: "",
      email: "",
      enabled: true,
      accountLocked: false,
      accountExpiredDate: undefined,
      credentialsExpiredDate: undefined,
      roles: isEditMode ? [] : ["ROLE_USER"],
    },
  });

  useEffect(() => {
    if (isEditMode && existingUser) {
      reset({
        username: existingUser.username,
        firstName: existingUser.firstName,
        lastName: existingUser.lastName ?? "",
        email: existingUser.email,
        enabled: existingUser.enabled,
        accountLocked: existingUser.accountLocked,
        accountExpiredDate: existingUser.accountExpiredDate,
        credentialsExpiredDate: existingUser.credentialsExpiredDate,
        roles: existingUser.roles,
      });
    }
  }, [existingUser, isEditMode, reset]);

  const selectedRoles = watch("roles");

  const toggleRole = (roleValue: string) => {
    const next = selectedRoles.includes(roleValue)
      ? selectedRoles.filter((r) => r !== roleValue)
      : [...selectedRoles, roleValue];
    setValue("roles", next, { shouldValidate: true });
  };

  const onSubmit = async (values: AdminUserFormValues) => {
    setFormError(null);
    setHasConflict(false);

    try {
      if (isEditMode) {
        if (!existingUser) {
          return;
        }
        const { data, error } = await apiClient.PUT("/api/admin/users/{id}", {
          params: { path: { id: numericId } },
          body: {
            firstName: values.firstName.trim(),
            lastName: values.lastName?.trim() || undefined,
            email: values.email.trim(),
            enabled: values.enabled,
            accountLocked: values.accountLocked,
            accountExpiredDate: values.accountExpiredDate,
            credentialsExpiredDate: values.credentialsExpiredDate,
            roles: values.roles,
            version: existingUser.version,
          },
        });
        if (error || !data) {
          const apiError = extractApiError(error, t("messages.unexpectedError"));
          if (apiError.code === "OPTIMISTIC_LOCK_CONFLICT") {
            setHasConflict(true);
            setFormError(apiError.message);
            return;
          }
          const mapped = applyApiFieldErrors(apiError, setError, ADMIN_USER_FIELDS);
          if (!mapped) {
            setFormError(apiError.message);
          }
          return;
        }
        if (currentUser && currentUser.id === data.id) {
          setUser(data);
        }
        await queryClient.invalidateQueries({ queryKey: ["admin", "users"] });
        pushMessage("success", t("screens.adminUserEdit.updated"));
        navigate("/admin/master/users", { replace: true });
      } else {
        const { data, error } = await apiClient.POST("/api/admin/users", {
          body: {
            username: values.username.trim(),
            password: values.password ?? "",
            confirmPassword: values.confirmPassword ?? "",
            firstName: values.firstName.trim(),
            lastName: values.lastName?.trim() || undefined,
            email: values.email.trim(),
            enabled: values.enabled,
            accountLocked: values.accountLocked,
            accountExpiredDate: values.accountExpiredDate,
            credentialsExpiredDate: values.credentialsExpiredDate,
            roles: values.roles,
          },
        });
        if (error || !data) {
          const apiError = extractApiError(error, t("messages.unexpectedError"));
          const mapped = applyApiFieldErrors(apiError, setError, ADMIN_USER_FIELDS);
          if (!mapped) {
            setFormError(apiError.message);
          }
          return;
        }
        await queryClient.invalidateQueries({ queryKey: ["admin", "users"] });
        pushMessage("success", t("screens.adminUserNew.created"));
        navigate("/admin/master/users", { replace: true });
      }
    } catch {
      setFormError(t("messages.unexpectedError"));
    }
  };

  if (isEditMode && isUserLoading) {
    return (
      <AppLayout showAdminSidebar title={t("screens.adminUserEdit.title")}>
        <Card>
          <CardContent>
            <p className="text-sm text-slate-500">{t("app.loading")}</p>
          </CardContent>
        </Card>
      </AppLayout>
    );
  }

  const firstNameField = (
    <FormField
      htmlFor="admin-user-first-name"
      label={t("user.firstName")}
      required
      error={errors.firstName?.message}
    >
      <Input
        id="admin-user-first-name"
        {...getFormFieldAria("admin-user-first-name", errors.firstName?.message)}
        {...register("firstName")}
      />
    </FormField>
  );

  const lastNameField = (
    <FormField
      htmlFor="admin-user-last-name"
      label={t("user.lastName")}
      error={errors.lastName?.message}
    >
      <Input
        id="admin-user-last-name"
        {...getFormFieldAria("admin-user-last-name", errors.lastName?.message)}
        {...register("lastName")}
      />
    </FormField>
  );

  return (
    <AppLayout
      showAdminSidebar
      title={isEditMode ? t("screens.adminUserEdit.title") : t("screens.adminUserNew.title")}
    >
      <Card>
        <CardHeader>
          <CardTitle>
            {isEditMode ? t("screens.adminUserEdit.title") : t("screens.adminUserNew.title")}
          </CardTitle>
          <CardDescription>
            {isEditMode
              ? t("screens.adminUserEdit.description")
              : t("screens.adminUserNew.description")}
          </CardDescription>
        </CardHeader>
        <CardContent>
          <form onSubmit={handleSubmit(onSubmit)} className="space-y-5" noValidate>
            <ConflictAlert
              message={formError}
              hasConflict={hasConflict}
              onReload={() => {
                setHasConflict(false);
                setFormError(null);
                void refetchUser();
              }}
            />

            <FormField
              htmlFor="admin-user-username"
              label={t("user.username")}
              required={!isEditMode}
              error={errors.username?.message}
            >
              <Input
                id="admin-user-username"
                readOnly={isEditMode}
                disabled={isEditMode}
                {...getFormFieldAria("admin-user-username", errors.username?.message)}
                {...register("username")}
              />
              {isEditMode && currentUser && existingUser && currentUser.id === existingUser.id && (
                <Link
                  to="/profile/password"
                  className="inline-block pt-1 text-sm text-sky-700 hover:underline"
                >
                  {t("screens.profile.changePasswordLink")}
                </Link>
              )}
            </FormField>

            {!isEditMode && (
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <FormField
                  htmlFor="admin-user-password"
                  label={t("user.password")}
                  required
                  error={errors.password?.message}
                >
                  <Input
                    id="admin-user-password"
                    type="password"
                    autoComplete="new-password"
                    {...getFormFieldAria("admin-user-password", errors.password?.message)}
                    {...register("password")}
                  />
                </FormField>
                <FormField
                  htmlFor="admin-user-confirm-password"
                  label={t("user.confirmPassword")}
                  required
                  error={errors.confirmPassword?.message}
                >
                  <Input
                    id="admin-user-confirm-password"
                    type="password"
                    autoComplete="new-password"
                    {...getFormFieldAria(
                      "admin-user-confirm-password",
                      errors.confirmPassword?.message,
                    )}
                    {...register("confirmPassword")}
                  />
                </FormField>
              </div>
            )}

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
              htmlFor="admin-user-email"
              label={t("user.email")}
              required
              error={errors.email?.message}
            >
              <Input
                id="admin-user-email"
                type="email"
                {...getFormFieldAria("admin-user-email", errors.email?.message)}
                {...register("email")}
              />
            </FormField>

            <fieldset className="space-y-3 rounded-md border border-slate-200 p-4">
              <legend className="px-1 text-sm font-medium text-slate-700">
                {t("screens.adminUserEdit.accountSettings")}
              </legend>
              <div className="flex flex-wrap gap-6">
                <label className="flex items-center gap-2 text-sm text-slate-700">
                  <Checkbox {...register("enabled")} />
                  <span>{t("user.enabled")}</span>
                </label>
                <label className="flex items-center gap-2 text-sm text-slate-700">
                  <Checkbox {...register("accountLocked")} />
                  <span>{t("user.accountLocked")}</span>
                </label>
              </div>

              <div className="grid grid-cols-1 gap-4 pt-2 sm:grid-cols-2">
                <FormField
                  htmlFor="admin-user-account-expired"
                  label={t("user.accountExpiredDate")}
                >
                  <Controller
                    control={control}
                    name="accountExpiredDate"
                    render={({ field }) => (
                      <DateTimePicker
                        id="admin-user-account-expired"
                        value={field.value}
                        onChange={field.onChange}
                      />
                    )}
                  />
                </FormField>
                <FormField
                  htmlFor="admin-user-credentials-expired"
                  label={t("user.credentialsExpiredDate")}
                >
                  <Controller
                    control={control}
                    name="credentialsExpiredDate"
                    render={({ field }) => (
                      <DateTimePicker
                        id="admin-user-credentials-expired"
                        value={field.value}
                        onChange={field.onChange}
                      />
                    )}
                  />
                </FormField>
              </div>
            </fieldset>

            <fieldset className="space-y-2 rounded-md border border-slate-200 p-4">
              <legend className="px-1 text-sm font-medium text-slate-700">
                {t("screens.adminUserEdit.assignRoles")}
              </legend>
              <div className="flex flex-wrap gap-4">
                {roleOptions.map((role) => (
                  <label
                    key={role.value}
                    className="flex items-center gap-2 text-sm text-slate-700"
                  >
                    <Checkbox
                      checked={selectedRoles.includes(role.value)}
                      onChange={() => toggleRole(role.value)}
                    />
                    <span>
                      {t(`roles.names.${role.value}`, { defaultValue: role.value })}{" "}
                      <span className="text-xs text-slate-500">
                        ({t(`roles.descriptions.${role.value}`, { defaultValue: role.label })})
                      </span>
                    </span>
                  </label>
                ))}
              </div>
              {errors.roles && (
                <p role="alert" className="text-xs text-red-600">
                  {errors.roles.message}
                </p>
              )}
            </fieldset>

            <div className="flex flex-wrap items-center gap-2 pt-2">
              <Button type="submit" loading={isSubmitting}>
                {isEditMode ? t("button.update") : t("button.create")}
              </Button>
              <Link to="/admin/master/users">
                <Button type="button" variant="outline">
                  {t("button.back")}
                </Button>
              </Link>
            </div>
          </form>
        </CardContent>
      </Card>
    </AppLayout>
  );
}
