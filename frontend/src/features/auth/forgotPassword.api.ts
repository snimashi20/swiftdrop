import { api, getApiErrorMessage } from "../../lib/api";

export interface PasswordResetApiResponse {
  success: boolean;
  message: string;
  email?: string | null;
  expiresInSeconds?: number;
  resendCooldownSeconds?: number;
}

export async function requestPasswordReset(
  email: string
): Promise<PasswordResetApiResponse> {
  const normalizedEmail = email.trim().toLowerCase();
  try {
    const { data } = await api.post<PasswordResetApiResponse>(
      "/auth/forgot-password",
      { email: normalizedEmail }
    );
    return {
      success: data.success ?? true,
      message: data.message || `Verification code sent to ${normalizedEmail}`,
      email: data.email || normalizedEmail,
      expiresInSeconds: data.expiresInSeconds ?? 600,
      resendCooldownSeconds: data.resendCooldownSeconds ?? 30,
    };
  } catch (error) {
    throw new Error(
      getApiErrorMessage(
        error,
        "We could not send a verification code right now. Please try again."
      )
    );
  }
}

export async function verifyResetCode(
  email: string,
  code: string
): Promise<PasswordResetApiResponse> {
  const normalizedEmail = email.trim().toLowerCase();
  const trimmedCode = code.trim();
  try {
    const { data } = await api.post<PasswordResetApiResponse>(
      "/auth/verify-reset-code",
      {
        email: normalizedEmail,
        code: trimmedCode,
      }
    );
    return {
      success: data.success ?? true,
      message: data.message || "Verification code verified.",
      email: data.email || normalizedEmail,
    };
  } catch (error) {
    throw new Error(
      getApiErrorMessage(
        error,
        "Invalid or expired verification code. Please try again."
      )
    );
  }
}

export async function resetPassword(
  email: string,
  code: string,
  newPassword: string
): Promise<PasswordResetApiResponse> {
  const normalizedEmail = email.trim().toLowerCase();
  const trimmedCode = code.trim();
  try {
    const { data } = await api.post<PasswordResetApiResponse>(
      "/auth/reset-password",
      {
        email: normalizedEmail,
        code: trimmedCode,
        newPassword,
      }
    );
    return {
      success: data.success ?? true,
      message: data.message || "Your password has been reset successfully.",
    };
  } catch (error) {
    throw new Error(
      getApiErrorMessage(
        error,
        "Could not reset your password. Please try again."
      )
    );
  }
}
