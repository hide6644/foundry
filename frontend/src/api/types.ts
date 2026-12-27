import type { components } from "./generated/schema";

export type AuthUser = components["schemas"]["AuthUserResponse"];
export type ApiError = components["schemas"]["ErrorResponse"];
export type ApiFieldError = components["schemas"]["FieldErrorDetail"];
export type MessageResult = components["schemas"]["MessageResponse"];
export type CsrfTokenData = components["schemas"]["CsrfTokenResponse"];
export type RoleOption = components["schemas"]["RoleOptionResponse"];
export type ActiveUserItem = components["schemas"]["ActiveUserResponse"];
export type ActiveUsersData = components["schemas"]["ActiveUsersResponse"];
export type AdminSummary = components["schemas"]["AdminSummaryResponse"];
export type UserSummary = components["schemas"]["UserSummaryResponse"];
export type PagedUserSummary = components["schemas"]["PagedResponseUserSummaryResponse"];
export type BulkDeleteUsersResult = components["schemas"]["BulkDeleteUsersResponse"];
export type UserImportResult = components["schemas"]["UserImportResponse"];
export type ImportErrorItem = components["schemas"]["ImportErrorDetail"];
export type HealthData = components["schemas"]["HealthResponse"];

export type LoginPayload = components["schemas"]["LoginRequest"];
export type SignupPayload = components["schemas"]["SignupRequest"];
export type SignupVerifyPayload = components["schemas"]["SignupVerifyRequest"];
export type PasswordRecoveryPayload = components["schemas"]["PasswordRecoveryRequest"];
export type PasswordResetPayload = components["schemas"]["PasswordResetRequest"];
export type PasswordChangePayload = components["schemas"]["PasswordChangeRequest"];
export type SelfProfileUpdatePayload = components["schemas"]["SelfProfileUpdateRequest"];
export type AdminUserCreatePayload = components["schemas"]["AdminUserCreateRequest"];
export type AdminUserUpdatePayload = components["schemas"]["AdminUserUpdateRequest"];
export type BulkDeleteUsersPayload = components["schemas"]["BulkDeleteUsersRequest"];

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
