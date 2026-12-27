import type { FieldValues, Path, UseFormSetError } from "react-hook-form";
import type { ApiError } from "../api/types";

export const BASIC_LATIN_REGEX = /^[\u0000-\u007F]*$/;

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
