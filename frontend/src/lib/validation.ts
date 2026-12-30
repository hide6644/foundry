import type { TFunction } from "i18next";
import type { FieldValues, Path, UseFormSetError } from "react-hook-form";
import { z } from "zod";
import type { ApiError } from "../api/types";

const USERNAME_REGEX = /^[a-zA-Z0-9._-]+$/;
const USERNAME_MIN_LENGTH = 3;
const USERNAME_MAX_LENGTH = 32;
const PASSWORD_MIN_LENGTH = 10;
export const PASSWORD_MAX_LENGTH = 80;
const NAME_MAX_LENGTH = 64;
const EMAIL_MAX_LENGTH = 255;

export function usernameSchema(t: TFunction) {
  return z
    .string()
    .trim()
    .min(USERNAME_MIN_LENGTH, t("validation.minLength", { min: USERNAME_MIN_LENGTH }))
    .max(USERNAME_MAX_LENGTH, t("validation.maxLength", { max: USERNAME_MAX_LENGTH }))
    .regex(USERNAME_REGEX, t("validation.usernameFormat"));
}

export function passwordSchema(t: TFunction) {
  return z
    .string()
    .min(PASSWORD_MIN_LENGTH, t("validation.minLength", { min: PASSWORD_MIN_LENGTH }))
    .max(PASSWORD_MAX_LENGTH, t("validation.maxLength", { max: PASSWORD_MAX_LENGTH }));
}

export function confirmPasswordSchema(t: TFunction) {
  return z
    .string()
    .min(1, t("validation.required"))
    .max(PASSWORD_MAX_LENGTH, t("validation.maxLength", { max: PASSWORD_MAX_LENGTH }));
}

export function firstNameSchema(t: TFunction) {
  return z
    .string()
    .trim()
    .min(1, t("validation.required"))
    .max(NAME_MAX_LENGTH, t("validation.maxLength", { max: NAME_MAX_LENGTH }));
}

export function lastNameSchema(t: TFunction) {
  return z
    .string()
    .trim()
    .max(NAME_MAX_LENGTH, t("validation.maxLength", { max: NAME_MAX_LENGTH }))
    .optional();
}

export function emailSchema(t: TFunction) {
  return z
    .string()
    .trim()
    .min(1, t("validation.required"))
    .max(EMAIL_MAX_LENGTH, t("validation.maxLength", { max: EMAIL_MAX_LENGTH }))
    .pipe(z.email(t("validation.email")));
}

export function applyApiFieldErrors<T extends FieldValues>(
  apiError: ApiError,
  setError: UseFormSetError<T>,
  knownFields: readonly Path<T>[],
): boolean {
  let applied = false;
  const fieldSet = new Set<string>(knownFields);
  for (const fieldError of apiError.fieldErrors ?? []) {
    if (fieldSet.has(fieldError.field)) {
      setError(fieldError.field as Path<T>, {
        type: "server",
        message: fieldError.message,
      });
      applied = true;
    }
  }
  return applied;
}
