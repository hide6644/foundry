import type { components } from "./generated/schema";

export type AuthUser = components["schemas"]["AuthUserResponse"];
export type ApiError = components["schemas"]["ErrorResponse"];
export type RoleOption = components["schemas"]["RoleOptionResponse"];
export type ActiveUsersData = components["schemas"]["ActiveUsersResponse"];
export type AdminSummary = components["schemas"]["AdminSummaryResponse"];
export type UserSummary = components["schemas"]["UserSummaryResponse"];
export type PagedUserSummary = components["schemas"]["PagedResponseUserSummaryResponse"];
export type UserImportResult = components["schemas"]["UserImportResponse"];
export type ImportErrorItem = components["schemas"]["ImportErrorDetail"];
export type ImportFileType = components["schemas"]["UserImportForm"]["fileType"];

export function extractApiError(error: unknown, fallbackMessage: string): ApiError {
  if (
    error &&
    typeof error === "object" &&
    "code" in error &&
    "message" in error &&
    typeof (error as { code: unknown }).code === "string" &&
    typeof (error as { message: unknown }).message === "string"
  ) {
    const candidate = error as Partial<ApiError>;
    return {
      code: candidate.code ?? "UNKNOWN_ERROR",
      message: candidate.message ?? fallbackMessage,
      fieldErrors: Array.isArray(candidate.fieldErrors) ? candidate.fieldErrors : [],
    };
  }
  return {
    code: "UNKNOWN_ERROR",
    message: fallbackMessage,
    fieldErrors: [],
  };
}
