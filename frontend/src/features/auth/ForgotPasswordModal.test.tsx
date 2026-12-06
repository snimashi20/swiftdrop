import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { api } from "../../lib/api";
import { useAuth } from "./AuthContext";
import { ForgotPasswordModal } from "./ForgotPasswordModal";
import { LoginPage } from "./LoginPage";
import * as forgotPasswordApi from "./forgotPassword.api";

vi.mock("./AuthContext", () => ({
  useAuth: vi.fn(),
}));

describe("ForgotPassword flow", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(useAuth).mockReturnValue({
      user: null,
      isLoading: false,
      login: vi.fn(),
      signup: vi.fn(),
      selectRole: vi.fn(),
      refreshProfile: vi.fn(),
      logout: vi.fn(),
      hasRole: vi.fn(),
    });
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("adds Forgot password trigger on LoginPage without disturbing existing elements", () => {
    render(
      <MemoryRouter>
        <LoginPage />
      </MemoryRouter>
    );

    expect(screen.getByRole("button", { name: /continue with google/i })).toBeInTheDocument();
    expect(screen.getByLabelText(/email address/i)).toBeInTheDocument();
    expect(screen.getByLabelText(/password/i)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /sign in/i })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /create an account/i })).toBeInTheDocument();

    const trigger = screen.getByRole("button", { name: /forgot password\?/i });
    expect(trigger).toBeInTheDocument();

    fireEvent.click(trigger);
    expect(screen.getByRole("dialog")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: /find your account/i })).toBeInTheDocument();
  });

  it("validates empty and invalid email in Step 1 and trims whitespace on submit", async () => {
    const requestSpy = vi
      .spyOn(forgotPasswordApi, "requestPasswordReset")
      .mockResolvedValueOnce({
        success: true,
        message: "Verification code sent to alex@swiftdrop.io",
        email: "alex@swiftdrop.io",
        expiresInSeconds: 600,
        resendCooldownSeconds: 30,
      });

    render(<ForgotPasswordModal isOpen onClose={vi.fn()} />);

    const continueBtn = screen.getByRole("button", { name: /continue/i });
    await userEvent.click(continueBtn);
    expect(screen.getByText(/enter your email address/i)).toBeInTheDocument();
    expect(requestSpy).not.toHaveBeenCalled();

    const emailInput = screen.getByLabelText(/enter your email/i);
    await userEvent.type(emailInput, "not-an-email");
    await userEvent.click(continueBtn);
    expect(screen.getByText(/enter a valid email address/i)).toBeInTheDocument();
    expect(requestSpy).not.toHaveBeenCalled();

    await userEvent.clear(emailInput);
    await userEvent.type(emailInput, "  Alex@SwiftDrop.io  ");
    await userEvent.click(continueBtn);

    await waitFor(() => {
      expect(requestSpy).toHaveBeenCalledWith("Alex@SwiftDrop.io");
      expect(screen.getByRole("heading", { name: /enter verification code/i })).toBeInTheDocument();
    });
    expect(screen.getByText("alex@swiftdrop.io")).toBeInTheDocument();
    expect(screen.queryByText(/dev mode/i)).not.toBeInTheDocument();
  });

  it("supports OTP paste, validation, change email, resend, and full password reset", async () => {
    const requestSpy = vi
      .spyOn(forgotPasswordApi, "requestPasswordReset")
      .mockResolvedValueOnce({
        success: true,
        message: "Verification code sent to alex@swiftdrop.io",
        email: "alex@swiftdrop.io",
        expiresInSeconds: 600,
        resendCooldownSeconds: 0,
      })
      .mockResolvedValueOnce({
        success: true,
        message: "Verification code sent to alex@swiftdrop.io",
        email: "alex@swiftdrop.io",
        expiresInSeconds: 600,
        resendCooldownSeconds: 30,
      });

    const verifySpy = vi
      .spyOn(forgotPasswordApi, "verifyResetCode")
      .mockRejectedValueOnce(new Error("Invalid verification code. 4 attempts remaining."))
      .mockResolvedValueOnce({
        success: true,
        message: "Verification code verified.",
        email: "alex@swiftdrop.io",
      });

    const resetSpy = vi
      .spyOn(forgotPasswordApi, "resetPassword")
      .mockResolvedValueOnce({
        success: true,
        message: "Your password has been reset successfully.",
      });

    const onClose = vi.fn();
    render(<ForgotPasswordModal isOpen onClose={onClose} />);

    // Step 1
    await userEvent.type(screen.getByLabelText(/enter your email/i), "alex@swiftdrop.io");
    await userEvent.click(screen.getByRole("button", { name: /continue/i }));

    await waitFor(() => {
      expect(screen.getByRole("heading", { name: /enter verification code/i })).toBeInTheDocument();
    });

    // Empty OTP validation
    await userEvent.click(screen.getByRole("button", { name: /verify code/i }));
    expect(screen.getByText(/enter the verification code sent to your email/i)).toBeInTheDocument();

    // Resend works when cooldown is 0
    await userEvent.click(screen.getByRole("button", { name: /resend code/i }));
    await waitFor(() => {
      expect(requestSpy).toHaveBeenCalledTimes(2);
      expect(screen.getByText(/a new verification code was sent/i)).toBeInTheDocument();
    });

    // Paste 6 digits into first OTP box
    const digit1 = screen.getByLabelText("Verification code digit 1");
    fireEvent.paste(digit1, {
      clipboardData: {
        getData: () => "123456",
      },
    });
    expect(screen.getByLabelText("Verification code digit 6")).toHaveValue("6");

    // First verify fails with backend error
    await userEvent.click(screen.getByRole("button", { name: /verify code/i }));
    await waitFor(() => {
      expect(screen.getByRole("alert")).toHaveTextContent(/invalid verification code/i);
    });

    // Second verify succeeds
    await userEvent.click(screen.getByRole("button", { name: /verify code/i }));
    await waitFor(() => {
      expect(verifySpy).toHaveBeenCalledWith("alex@swiftdrop.io", "123456");
      expect(screen.getByRole("heading", { name: /reset your password/i })).toBeInTheDocument();
    });

    // Step 3: Password toggles + validation
    const newPasswordInput = screen.getByLabelText(/^new password$/i);
    const confirmPasswordInput = screen.getByLabelText(/^confirm password$/i);

    expect(newPasswordInput).toHaveAttribute("type", "password");
    await userEvent.click(screen.getByRole("button", { name: /show new password/i }));
    expect(newPasswordInput).toHaveAttribute("type", "text");

    expect(confirmPasswordInput).toHaveAttribute("type", "password");
    await userEvent.click(screen.getByRole("button", { name: /show confirm password/i }));
    expect(confirmPasswordInput).toHaveAttribute("type", "text");

    // Weak / mismatched validation
    await userEvent.type(newPasswordInput, "short");
    await userEvent.type(confirmPasswordInput, "other");
    await userEvent.click(screen.getByRole("button", { name: /reset password/i }));
    expect(screen.getByText(/use at least 8 characters/i)).toBeInTheDocument();
    expect(screen.getByText(/passwords do not match/i)).toBeInTheDocument();

    // Valid matching passwords
    await userEvent.clear(newPasswordInput);
    await userEvent.clear(confirmPasswordInput);
    await userEvent.type(newPasswordInput, "SwiftDrop2026");
    await userEvent.type(confirmPasswordInput, "SwiftDrop2026");
    await userEvent.click(screen.getByRole("button", { name: /reset password/i }));

    await waitFor(() => {
      expect(resetSpy).toHaveBeenCalledWith("alex@swiftdrop.io", "123456", "SwiftDrop2026");
      expect(screen.getByRole("heading", { name: /password reset complete/i })).toBeInTheDocument();
    });

    await userEvent.click(screen.getByRole("button", { name: /back to login/i }));
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it("allows changing email from Step 2 while preserving the entered email", async () => {
    vi.spyOn(forgotPasswordApi, "requestPasswordReset").mockResolvedValueOnce({
      success: true,
      message: "Verification code sent to typo@swiftdrop.io",
      email: "typo@swiftdrop.io",
      expiresInSeconds: 600,
      resendCooldownSeconds: 30,
    });

    render(<ForgotPasswordModal isOpen onClose={vi.fn()} />);

    await userEvent.type(screen.getByLabelText(/enter your email/i), "typo@swiftdrop.io");
    await userEvent.click(screen.getByRole("button", { name: /continue/i }));

    await waitFor(() => {
      expect(screen.getByRole("button", { name: /change email/i })).toBeInTheDocument();
    });

    await userEvent.click(screen.getByRole("button", { name: /change email/i }));
    expect(screen.getByRole("heading", { name: /find your account/i })).toBeInTheDocument();
    expect(screen.getByLabelText(/enter your email/i)).toHaveValue("typo@swiftdrop.io");
  });

  it("calls the three Spring Boot auth endpoints in forgotPassword.api", async () => {
    const postSpy = vi
      .spyOn(api, "post")
      .mockResolvedValueOnce({
        data: {
          success: true,
          message: "Verification code sent to rider@swiftdrop.io",
          email: "rider@swiftdrop.io",
          expiresInSeconds: 600,
          resendCooldownSeconds: 30,
        },
      })
      .mockResolvedValueOnce({
        data: {
          success: true,
          message: "Verification code verified.",
          email: "rider@swiftdrop.io",
        },
      })
      .mockResolvedValueOnce({
        data: {
          success: true,
          message: "Your password has been reset successfully.",
        },
      });

    const sent = await forgotPasswordApi.requestPasswordReset("  Rider@SwiftDrop.io ");
    expect(postSpy).toHaveBeenNthCalledWith(1, "/auth/forgot-password", {
      email: "rider@swiftdrop.io",
    });
    expect(sent.email).toBe("rider@swiftdrop.io");

    const verified = await forgotPasswordApi.verifyResetCode("rider@swiftdrop.io", " 654321 ");
    expect(postSpy).toHaveBeenNthCalledWith(2, "/auth/verify-reset-code", {
      email: "rider@swiftdrop.io",
      code: "654321",
    });
    expect(verified.success).toBe(true);

    const reset = await forgotPasswordApi.resetPassword(
      "rider@swiftdrop.io",
      "654321",
      "NewPassword123"
    );
    expect(postSpy).toHaveBeenNthCalledWith(3, "/auth/reset-password", {
      email: "rider@swiftdrop.io",
      code: "654321",
      newPassword: "NewPassword123",
    });
    expect(reset.success).toBe(true);
  });
});
