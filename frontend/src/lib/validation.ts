import type { FieldValues, Path, UseFormSetError } from "react-hook-form";
import type { ApiError } from "../api/types";

export const USERNAME_REGEX = /^[a-zA-Z0-9._-]+$/;
export const USERNAME_MIN_LENGTH = 3;
export const USERNAME_MAX_LENGTH = 32;
export const PASSWORD_MIN_LENGTH = 10;
export const EMAIL_MAX_LENGTH = 255;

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
