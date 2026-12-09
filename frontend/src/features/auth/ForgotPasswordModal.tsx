import {
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  Eye,
  EyeOff,
  KeyRound,
  Loader2,
  LockKeyhole,
  MailCheck,
  RefreshCw,
  X,
} from "lucide-react";
import { useEffect, useRef, useState, type ClipboardEvent, type FormEvent, type KeyboardEvent } from "react";
import { z } from "zod";
import {
  requestPasswordReset,
  resetPassword,
  verifyResetCode,
} from "./forgotPassword.api";

type RecoveryStep = "find-account" | "verify-code" | "reset-password" | "success";

interface ForgotPasswordModalProps {
  isOpen: boolean;
  onClose: () => void;
}

const OTP_LENGTH = 6;
const emailSchema = z
  .string()
  .trim()
  .min(1, "Enter your email address")
  .email("Enter a valid email address");

function getPasswordStrength(password: string): {
  score: number;
  label: string;
  barClass: string;
  hasMinLength: boolean;
  hasLetterAndNumber: boolean;
} {
  const hasMinLength = password.length >= 8;
  const hasLetterAndNumber = /[A-Za-z]/.test(password) && /\d/.test(password);
  const hasMixedCase = /[a-z]/.test(password) && /[A-Z]/.test(password);
  const hasSymbol = /[^A-Za-z0-9]/.test(password);

  let score = 0;
  if (hasMinLength) score += 1;
  if (hasLetterAndNumber) score += 1;
  if (hasMixedCase) score += 1;
  if (hasSymbol || password.length >= 12) score += 1;

  if (!password) {
    return {
      score: 0,
      label: "",
      barClass: "bg-ink/10",
      hasMinLength,
      hasLetterAndNumber,
    };
  }
  if (score <= 1) {
    return {
      score: 1,
      label: "Weak",
      barClass: "bg-rose-500",
      hasMinLength,
      hasLetterAndNumber,
    };
  }
  if (score === 2) {
    return {
      score: 2,
      label: "Fair",
      barClass: "bg-amber-500",
      hasMinLength,
      hasLetterAndNumber,
    };
  }
  if (score === 3) {
    return {
      score: 3,
      label: "Good",
      barClass: "bg-emerald-500",
      hasMinLength,
      hasLetterAndNumber,
    };
  }
  return {
    score: 4,
    label: "Strong",
    barClass: "bg-emerald-600",
    hasMinLength,
    hasLetterAndNumber,
  };
}

export function ForgotPasswordModal({ isOpen, onClose }: ForgotPasswordModalProps) {
  const [step, setStep] = useState<RecoveryStep>("find-account");

  // Step 1 state
  const [emailInput, setEmailInput] = useState("");
  const [emailError, setEmailError] = useState("");
  const [verifiedEmail, setVerifiedEmail] = useState("");

  // Step 2 state
  const [otpDigits, setOtpDigits] = useState<string[]>(() => Array(OTP_LENGTH).fill(""));
  const [otpError, setOtpError] = useState("");
  const [resendCooldown, setResendCooldown] = useState(0);
  const [resendMessage, setResendMessage] = useState("");
  const [verifiedCode, setVerifiedCode] = useState("");

  // Step 3 state
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [newPasswordError, setNewPasswordError] = useState("");
  const [confirmPasswordError, setConfirmPasswordError] = useState("");

  // Shared async/error state
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [isResending, setIsResending] = useState(false);
  const [serverError, setServerError] = useState("");

  const otpInputRefs = useRef<Array<HTMLInputElement | null>>([]);

  const resetAllState = () => {
    setStep("find-account");
    setEmailInput("");
    setEmailError("");
    setVerifiedEmail("");
    setOtpDigits(Array(OTP_LENGTH).fill(""));
    setOtpError("");
    setResendCooldown(0);
    setResendMessage("");
    setVerifiedCode("");
    setNewPassword("");
    setConfirmPassword("");
    setShowNewPassword(false);
    setShowConfirmPassword(false);
    setNewPasswordError("");
    setConfirmPasswordError("");
    setIsSubmitting(false);
    setIsResending(false);
    setServerError("");
  };

  useEffect(() => {
    if (!isOpen) {
      resetAllState();
    }
  }, [isOpen]);

  useEffect(() => {
    if (!isOpen) return;
    const handleKeyDown = (event: globalThis.KeyboardEvent) => {
      if (event.key === "Escape" && !isSubmitting && !isResending) {
        onClose();
      }
    };
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [isOpen, isSubmitting, isResending, onClose]);

  useEffect(() => {
    if (!isOpen || step !== "verify-code" || resendCooldown <= 0) return;
    const timer = window.setInterval(() => {
      setResendCooldown((prev) => (prev > 0 ? prev - 1 : 0));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [isOpen, step, resendCooldown]);

  useEffect(() => {
    if (isOpen && step === "verify-code") {
      const id = window.setTimeout(() => {
        otpInputRefs.current[0]?.focus();
      }, 30);
      return () => window.clearTimeout(id);
    }
  }, [isOpen, step]);

  if (!isOpen) return null;

  const handleClose = () => {
    if (isSubmitting || isResending) return;
    resetAllState();
    onClose();
  };

  // Step 1: Find account
  const handleFindAccountSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setServerError("");

    const parsed = emailSchema.safeParse(emailInput);
    if (!parsed.success) {
      setEmailError(parsed.error.issues[0]?.message || "Enter a valid email address");
      return;
    }

    const trimmedEmail = parsed.data;
    setEmailInput(trimmedEmail);
    setEmailError("");
    setIsSubmitting(true);

    try {
      const result = await requestPasswordReset(trimmedEmail);
      setVerifiedEmail(result.email || trimmedEmail.toLowerCase());
      setOtpDigits(Array(OTP_LENGTH).fill(""));
      setOtpError("");
      setResendMessage("");
      setResendCooldown(result.resendCooldownSeconds ?? 30);
      setStep("verify-code");
    } catch (error) {
      setServerError(
        error instanceof Error
          ? error.message
          : "Unable to send verification code. Please try again."
      );
    } finally {
      setIsSubmitting(false);
    }
  };

  // Step 2: OTP handling
  const handleOtpChange = (index: number, rawValue: string) => {
    const digitsOnly = rawValue.replace(/\D/g, "");
    setOtpError("");
    setServerError("");

    if (!digitsOnly) {
      const next = [...otpDigits];
      next[index] = "";
      setOtpDigits(next);
      return;
    }

    if (digitsOnly.length > 1) {
      const next = [...otpDigits];
      const startIndex = digitsOnly.length >= OTP_LENGTH ? 0 : index;
      for (let i = 0; i < digitsOnly.length && startIndex + i < OTP_LENGTH; i += 1) {
        next[startIndex + i] = digitsOnly[i];
      }
      setOtpDigits(next);
      const focusIdx = Math.min(startIndex + digitsOnly.length, OTP_LENGTH - 1);
      otpInputRefs.current[focusIdx]?.focus();
      return;
    }

    const next = [...otpDigits];
    next[index] = digitsOnly;
    setOtpDigits(next);
    if (index < OTP_LENGTH - 1) {
      otpInputRefs.current[index + 1]?.focus();
    }
  };

  const handleOtpKeyDown = (index: number, event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === "Backspace") {
      if (otpDigits[index]) {
        const next = [...otpDigits];
        next[index] = "";
        setOtpDigits(next);
        setOtpError("");
        return;
      }
      if (index > 0) {
        const next = [...otpDigits];
        next[index - 1] = "";
        setOtpDigits(next);
        setOtpError("");
        otpInputRefs.current[index - 1]?.focus();
      }
      return;
    }

    if (event.key === "ArrowLeft" && index > 0) {
      event.preventDefault();
      otpInputRefs.current[index - 1]?.focus();
    } else if (event.key === "ArrowRight" && index < OTP_LENGTH - 1) {
      event.preventDefault();
      otpInputRefs.current[index + 1]?.focus();
    }
  };

  const handleOtpPaste = (index: number, event: ClipboardEvent<HTMLInputElement>) => {
    const pasted = event.clipboardData.getData("text").replace(/\D/g, "");
    if (!pasted) return;
    event.preventDefault();
    setOtpError("");
    setServerError("");

    const next = [...otpDigits];
    const startIndex = pasted.length >= OTP_LENGTH ? 0 : index;
    for (let i = 0; i < pasted.length && startIndex + i < OTP_LENGTH; i += 1) {
      next[startIndex + i] = pasted[i];
    }
    setOtpDigits(next);
    const focusIdx = Math.min(startIndex + pasted.length, OTP_LENGTH - 1);
    otpInputRefs.current[focusIdx]?.focus();
  };

  const handleVerifyCodeSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setServerError("");

    const combinedCode = otpDigits.join("");
    if (combinedCode.length === 0) {
      setOtpError("Enter the verification code sent to your email");
      return;
    }
    if (combinedCode.length < OTP_LENGTH) {
      setOtpError(`Enter all ${OTP_LENGTH} digits of your verification code`);
      return;
    }

    setOtpError("");
    setIsSubmitting(true);

    try {
      await verifyResetCode(verifiedEmail, combinedCode);
      setVerifiedCode(combinedCode);
      setNewPassword("");
      setConfirmPassword("");
      setNewPasswordError("");
      setConfirmPasswordError("");
      setServerError("");
      setStep("reset-password");
    } catch (error) {
      setServerError(
        error instanceof Error
          ? error.message
          : "Invalid or expired verification code. Please try again."
      );
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleResendCode = async () => {
    if (resendCooldown > 0 || isResending || isSubmitting) return;
    setServerError("");
    setResendMessage("");
    setOtpError("");
    setIsResending(true);

    try {
      const result = await requestPasswordReset(verifiedEmail);
      const nextEmail = result.email || verifiedEmail;
      setOtpDigits(Array(OTP_LENGTH).fill(""));
      setResendCooldown(result.resendCooldownSeconds ?? 30);
      setResendMessage(`A new verification code was sent to ${nextEmail}.`);
      otpInputRefs.current[0]?.focus();
    } catch (error) {
      setServerError(
        error instanceof Error
          ? error.message
          : "Could not resend the verification code. Please try again."
      );
    } finally {
      setIsResending(false);
    }
  };

  const handleChangeEmail = () => {
    if (isSubmitting || isResending) return;
    setOtpDigits(Array(OTP_LENGTH).fill(""));
    setOtpError("");
    setResendMessage("");
    setServerError("");
    setStep("find-account");
  };

  // Step 3: Reset password
  const passwordStrength = getPasswordStrength(newPassword);

  const handleResetPasswordSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setServerError("");

    let hasError = false;
    if (!newPassword) {
      setNewPasswordError("Enter a new password");
      hasError = true;
    } else if (newPassword.length < 8) {
      setNewPasswordError("Use at least 8 characters");
      hasError = true;
    } else if (!/[A-Za-z]/.test(newPassword) || !/\d/.test(newPassword)) {
      setNewPasswordError("Include at least one letter and one number");
      hasError = true;
    } else {
      setNewPasswordError("");
    }

    if (!confirmPassword) {
      setConfirmPasswordError("Confirm your new password");
      hasError = true;
    } else if (confirmPassword !== newPassword) {
      setConfirmPasswordError("Passwords do not match");
      hasError = true;
    } else {
      setConfirmPasswordError("");
    }

    if (hasError) return;

    setIsSubmitting(true);
    try {
      await resetPassword(verifiedEmail, verifiedCode, newPassword);
      setVerifiedCode("");
      setNewPassword("");
      setConfirmPassword("");
      setOtpDigits(Array(OTP_LENGTH).fill(""));
      setStep("success");
    } catch (error) {
      setServerError(
        error instanceof Error
          ? error.message
          : "Could not reset your password. Please try again."
      );
    } finally {
      setIsSubmitting(false);
    }
  };

  const stepNumber =
    step === "find-account" ? 1 : step === "verify-code" ? 2 : step === "reset-password" ? 3 : 3;

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-ink/60 p-4 backdrop-blur-sm"
      onClick={(event) => {
        if (event.target === event.currentTarget) {
          handleClose();
        }
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="forgot-password-title"
        className="w-full max-w-md overflow-hidden rounded-3xl border border-ink/10 bg-white shadow-2xl"
      >
        {/* Top bar with step progress & close */}
        <div className="flex items-center justify-between border-b border-ink/10 bg-[#fbfcfa] px-6 py-4">
          {step !== "success" ? (
            <div className="flex items-center gap-2.5">
              <span className="text-xs font-bold uppercase tracking-wider text-ink/50">
                Step {stepNumber} of 3
              </span>
              <div className="flex items-center gap-1" aria-hidden="true">
                {[1, 2, 3].map((idx) => (
                  <span
                    key={idx}
                    className={`h-1.5 rounded-full transition-all ${idx <= stepNumber ? "w-5 bg-coral" : "w-2 bg-ink/15"
                      }`}
                  />
                ))}
              </div>
            </div>
          ) : (
            <span className="text-xs font-bold uppercase tracking-wider text-emerald-700">
              Account recovered
            </span>
          )}

          <button
            type="button"
            onClick={handleClose}
            disabled={isSubmitting || isResending}
            aria-label="Close password recovery"
            className="rounded-xl p-1.5 text-ink/40 transition hover:bg-ink/5 hover:text-ink disabled:opacity-50"
          >
            <X size={18} />
          </button>
        </div>

        <div className="p-6 sm:p-8">
          {/* Step 1: Find Your Account */}
          {step === "find-account" && (
            <form onSubmit={handleFindAccountSubmit} noValidate className="space-y-5">
              <div>
                <div className="mb-4 grid h-11 w-11 place-items-center rounded-xl bg-mint text-ink">
                  <KeyRound size={20} />
                </div>
                <h2
                  id="forgot-password-title"
                  className="font-display text-3xl font-bold text-ink"
                >
                  Find your account
                </h2>
                <p className="mt-2 text-sm text-ink/60">
                  Enter the email address associated with your SwiftDrop account and we&apos;ll send you a verification code.
                </p>
              </div>

              <label className="block space-y-1.5">
                <span className="text-sm font-semibold text-ink/80">Enter your email</span>
                <input
                  type="email"
                  autoComplete="email"
                  autoFocus
                  placeholder="you@example.com"
                  value={emailInput}
                  disabled={isSubmitting}
                  aria-invalid={Boolean(emailError)}
                  onChange={(event) => {
                    setEmailInput(event.target.value);
                    if (emailError) setEmailError("");
                    if (serverError) setServerError("");
                  }}
                  className={`w-full rounded-xl border bg-white px-3.5 py-3 text-sm outline-none transition placeholder:text-ink/30 disabled:opacity-60 ${emailError
                      ? "border-rose-500 focus:border-rose-500 focus:ring-4 focus:ring-rose-500/15"
                      : "border-ink/15 focus:border-coral focus:ring-4 focus:ring-coral/10"
                    }`}
                />
                {emailError && (
                  <span className="mt-1 block text-xs font-semibold text-rose-600">
                    {emailError}
                  </span>
                )}
              </label>

              {serverError && (
                <p className="rounded-lg bg-coral/10 px-3 py-2 text-sm text-coral" role="alert">
                  {serverError}
                </p>
              )}

              <div className="space-y-2.5 pt-1">
                <button
                  type="submit"
                  disabled={isSubmitting}
                  className="flex w-full items-center justify-center gap-2 rounded-xl bg-ink px-4 py-3.5 font-semibold text-white transition hover:bg-ink/90 disabled:opacity-60"
                >
                  {isSubmitting ? (
                    <>
                      <Loader2 size={18} className="animate-spin" />
                      <span>Sending code...</span>
                    </>
                  ) : (
                    <>
                      <span>Continue</span>
                      <ArrowRight size={18} />
                    </>
                  )}
                </button>

                <button
                  type="button"
                  onClick={handleClose}
                  disabled={isSubmitting}
                  className="flex w-full items-center justify-center gap-1.5 rounded-xl border border-ink/15 bg-white px-4 py-3 text-sm font-semibold text-ink/75 transition hover:bg-ink/[0.03] hover:text-ink disabled:opacity-60"
                >
                  <ArrowLeft size={16} />
                  <span>Back to login</span>
                </button>
              </div>
            </form>
          )}

          {/* Step 2: Verification Code (OTP) */}
          {step === "verify-code" && (
            <form onSubmit={handleVerifyCodeSubmit} noValidate className="space-y-5">
              <div>
                <div className="mb-4 grid h-11 w-11 place-items-center rounded-xl bg-mint text-ink">
                  <MailCheck size={20} />
                </div>
                <h2
                  id="forgot-password-title"
                  className="font-display text-3xl font-bold text-ink"
                >
                  Enter verification code
                </h2>
                <p className="mt-2 text-sm text-ink/60">
                  We sent a 6-digit code to{" "}
                  <span className="font-semibold text-ink">{verifiedEmail}</span>.{" "}
                  <button
                    type="button"
                    onClick={handleChangeEmail}
                    disabled={isSubmitting || isResending}
                    className="font-semibold text-coral hover:underline disabled:opacity-50"
                  >
                    Change email
                  </button>
                </p>
              </div>

              <div className="space-y-2">
                <span className="block text-sm font-semibold text-ink/80">
                  Verification code
                </span>
                <div className="grid grid-cols-6 gap-2">
                  {otpDigits.map((digit, index) => (
                    <input
                      key={index}
                      ref={(el) => {
                        otpInputRefs.current[index] = el;
                      }}
                      type="text"
                      inputMode="numeric"
                      pattern="[0-9]*"
                      autoComplete={index === 0 ? "one-time-code" : "off"}
                      maxLength={OTP_LENGTH}
                      value={digit}
                      disabled={isSubmitting || isResending}
                      aria-label={`Verification code digit ${index + 1}`}
                      aria-invalid={Boolean(otpError)}
                      onChange={(event) => handleOtpChange(index, event.target.value)}
                      onKeyDown={(event) => handleOtpKeyDown(index, event)}
                      onPaste={(event) => handleOtpPaste(index, event)}
                      className={`h-12 w-full rounded-xl border bg-white text-center text-lg font-bold text-ink outline-none transition disabled:opacity-60 ${otpError
                          ? "border-rose-500 focus:border-rose-500 focus:ring-4 focus:ring-rose-500/15"
                          : "border-ink/15 focus:border-coral focus:ring-4 focus:ring-coral/10"
                        }`}
                    />
                  ))}
                </div>
                {otpError && (
                  <span className="block text-xs font-semibold text-rose-600">
                    {otpError}
                  </span>
                )}
              </div>

              {resendMessage && (
                <p className="rounded-xl border border-emerald-200 bg-emerald-50 px-3 py-2 text-xs font-semibold text-emerald-800">
                  {resendMessage}
                </p>
              )}

              {serverError && (
                <p className="rounded-lg bg-coral/10 px-3 py-2 text-sm text-coral" role="alert">
                  {serverError}
                </p>
              )}

              <div className="flex items-center justify-between text-xs">
                <span className="text-ink/55">Didn&apos;t receive the code?</span>
                <button
                  type="button"
                  onClick={handleResendCode}
                  disabled={resendCooldown > 0 || isResending || isSubmitting}
                  className="inline-flex items-center gap-1.5 font-semibold text-coral transition hover:underline disabled:cursor-not-allowed disabled:text-ink/40 disabled:no-underline"
                >
                  <RefreshCw size={13} className={isResending ? "animate-spin" : ""} />
                  <span>
                    {isResending
                      ? "Resending..."
                      : resendCooldown > 0
                        ? `Resend code in ${resendCooldown}s`
                        : "Resend code"}
                  </span>
                </button>
              </div>

              <div className="space-y-2.5 pt-1">
                <button
                  type="submit"
                  disabled={isSubmitting || isResending}
                  className="flex w-full items-center justify-center gap-2 rounded-xl bg-ink px-4 py-3.5 font-semibold text-white transition hover:bg-ink/90 disabled:opacity-60"
                >
                  {isSubmitting ? (
                    <>
                      <Loader2 size={18} className="animate-spin" />
                      <span>Verifying...</span>
                    </>
                  ) : (
                    <>
                      <span>Verify code</span>
                      <ArrowRight size={18} />
                    </>
                  )}
                </button>

                <button
                  type="button"
                  onClick={handleClose}
                  disabled={isSubmitting || isResending}
                  className="flex w-full items-center justify-center gap-1.5 rounded-xl border border-ink/15 bg-white px-4 py-3 text-sm font-semibold text-ink/75 transition hover:bg-ink/[0.03] hover:text-ink disabled:opacity-60"
                >
                  <ArrowLeft size={16} />
                  <span>Back to login</span>
                </button>
              </div>
            </form>
          )}

          {/* Step 3: Reset Password */}
          {step === "reset-password" && (
            <form onSubmit={handleResetPasswordSubmit} noValidate className="space-y-4">
              <div className="mb-1">
                <div className="mb-4 grid h-11 w-11 place-items-center rounded-xl bg-mint text-ink">
                  <LockKeyhole size={20} />
                </div>
                <h2
                  id="forgot-password-title"
                  className="font-display text-3xl font-bold text-ink"
                >
                  Reset your password
                </h2>
                <p className="mt-2 text-sm text-ink/60">
                  Create a new password for{" "}
                  <span className="font-semibold text-ink">{verifiedEmail}</span>.
                </p>
              </div>

              {/* New Password */}
              <div className="space-y-1.5">
                <label
                  htmlFor="reset-new-password"
                  className="block text-sm font-semibold text-ink/80"
                >
                  New password
                </label>
                <div className="relative">
                  <input
                    id="reset-new-password"
                    type={showNewPassword ? "text" : "password"}
                    autoComplete="new-password"
                    autoFocus
                    placeholder="At least 8 characters"
                    value={newPassword}
                    disabled={isSubmitting}
                    aria-invalid={Boolean(newPasswordError)}
                    onChange={(event) => {
                      setNewPassword(event.target.value);
                      if (newPasswordError) setNewPasswordError("");
                      if (serverError) setServerError("");
                    }}
                    className={`w-full rounded-xl border bg-white py-3 pl-3.5 pr-11 text-sm outline-none transition placeholder:text-ink/30 disabled:opacity-60 ${newPasswordError
                        ? "border-rose-500 focus:border-rose-500 focus:ring-4 focus:ring-rose-500/15"
                        : "border-ink/15 focus:border-coral focus:ring-4 focus:ring-coral/10"
                      }`}
                  />
                  <button
                    type="button"
                    onClick={() => setShowNewPassword((prev) => !prev)}
                    aria-label={showNewPassword ? "Hide new password" : "Show new password"}
                    className="absolute right-3 top-1/2 -translate-y-1/2 rounded-lg p-1 text-ink/45 transition hover:bg-ink/5 hover:text-ink"
                  >
                    {showNewPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                  </button>
                </div>

                {newPassword && (
                  <div className="space-y-1.5 pt-1">
                    <div className="flex items-center gap-1.5">
                      {[1, 2, 3, 4].map((level) => (
                        <span
                          key={level}
                          className={`h-1.5 flex-1 rounded-full transition-colors ${level <= passwordStrength.score
                              ? passwordStrength.barClass
                              : "bg-ink/10"
                            }`}
                        />
                      ))}
                      <span className="ml-1 text-[11px] font-semibold text-ink/65">
                        {passwordStrength.label}
                      </span>
                    </div>
                  </div>
                )}

                <p className="text-xs text-ink/50">
                  Must be at least 8 characters and include a letter and a number.
                </p>

                {newPasswordError && (
                  <span className="block text-xs font-semibold text-rose-600">
                    {newPasswordError}
                  </span>
                )}
              </div>

              {/* Confirm Password */}
              <div className="space-y-1.5">
                <label
                  htmlFor="reset-confirm-password"
                  className="block text-sm font-semibold text-ink/80"
                >
                  Confirm password
                </label>
                <div className="relative">
                  <input
                    id="reset-confirm-password"
                    type={showConfirmPassword ? "text" : "password"}
                    autoComplete="new-password"
                    placeholder="Re-enter your new password"
                    value={confirmPassword}
                    disabled={isSubmitting}
                    aria-invalid={Boolean(confirmPasswordError)}
                    onChange={(event) => {
                      setConfirmPassword(event.target.value);
                      if (confirmPasswordError) setConfirmPasswordError("");
                      if (serverError) setServerError("");
                    }}
                    className={`w-full rounded-xl border bg-white py-3 pl-3.5 pr-11 text-sm outline-none transition placeholder:text-ink/30 disabled:opacity-60 ${confirmPasswordError
                        ? "border-rose-500 focus:border-rose-500 focus:ring-4 focus:ring-rose-500/15"
                        : "border-ink/15 focus:border-coral focus:ring-4 focus:ring-coral/10"
                      }`}
                  />
                  <button
                    type="button"
                    onClick={() => setShowConfirmPassword((prev) => !prev)}
                    aria-label={
                      showConfirmPassword ? "Hide confirm password" : "Show confirm password"
                    }
                    className="absolute right-3 top-1/2 -translate-y-1/2 rounded-lg p-1 text-ink/45 transition hover:bg-ink/5 hover:text-ink"
                  >
                    {showConfirmPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                  </button>
                </div>
                {confirmPasswordError && (
                  <span className="block text-xs font-semibold text-rose-600">
                    {confirmPasswordError}
                  </span>
                )}
              </div>

              {serverError && (
                <p className="rounded-lg bg-coral/10 px-3 py-2 text-sm text-coral" role="alert">
                  {serverError}
                </p>
              )}

              <div className="space-y-2.5 pt-2">
                <button
                  type="submit"
                  disabled={isSubmitting}
                  className="flex w-full items-center justify-center gap-2 rounded-xl bg-ink px-4 py-3.5 font-semibold text-white transition hover:bg-ink/90 disabled:opacity-60"
                >
                  {isSubmitting ? (
                    <>
                      <Loader2 size={18} className="animate-spin" />
                      <span>Resetting password...</span>
                    </>
                  ) : (
                    <>
                      <span>Reset password</span>
                      <ArrowRight size={18} />
                    </>
                  )}
                </button>

                <button
                  type="button"
                  onClick={handleClose}
                  disabled={isSubmitting}
                  className="flex w-full items-center justify-center gap-1.5 rounded-xl border border-ink/15 bg-white px-4 py-3 text-sm font-semibold text-ink/75 transition hover:bg-ink/[0.03] hover:text-ink disabled:opacity-60"
                >
                  <ArrowLeft size={16} />
                  <span>Back to login</span>
                </button>
              </div>
            </form>
          )}

          {/* Success State */}
          {step === "success" && (
            <div className="space-y-5 text-center">
              <div className="mx-auto grid h-14 w-14 place-items-center rounded-2xl bg-mint text-ink">
                <CheckCircle2 size={28} />
              </div>

              <div>
                <h2
                  id="forgot-password-title"
                  className="font-display text-3xl font-bold text-ink"
                >
                  Password reset complete
                </h2>
                <p className="mt-2 text-sm text-ink/60">
                  Your password for <span className="font-semibold text-ink">{verifiedEmail}</span>{" "}
                  has been updated. You can now sign in with your new password.
                </p>
              </div>

              <button
                type="button"
                onClick={handleClose}
                className="flex w-full items-center justify-center gap-2 rounded-xl bg-ink px-4 py-3.5 font-semibold text-white transition hover:bg-ink/90"
              >
                <span>Back to login</span>
                <ArrowRight size={18} />
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}

