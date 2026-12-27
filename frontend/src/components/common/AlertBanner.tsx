import { AlertCircle, CheckCircle2, Info, X } from "lucide-react";
import { useTranslation } from "react-i18next";
import { cn } from "../../lib/utils";
import { useFlashMessages, type FlashVariant } from "./FlashMessageContext";

const variantClasses: Record<FlashVariant, string> = {
  success: "border-emerald-200 bg-emerald-50 text-emerald-900",
  error: "border-red-200 bg-red-50 text-red-900",
  info: "border-sky-200 bg-sky-50 text-sky-900",
};

const variantIcon: Record<FlashVariant, typeof Info> = {
  success: CheckCircle2,
  error: AlertCircle,
  info: Info,
};

export function AlertBanner() {
  const { messages, dismissMessage } = useFlashMessages();
  const { t } = useTranslation();

  if (messages.length === 0) {
    return null;
  }

  return (
    <div className="mb-4 space-y-2" role="region" aria-live="polite">
      {messages.map((msg) => {
        const Icon = variantIcon[msg.variant];
        return (
          <div
            key={msg.id}
            role={msg.variant === "error" ? "alert" : "status"}
            className={cn(
              "flex items-start justify-between gap-3 rounded-md border px-4 py-3 text-sm",
              variantClasses[msg.variant],
            )}
          >
            <div className="flex items-start gap-2">
              <Icon className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              <span>{msg.text}</span>
            </div>
            <button
              type="button"
              onClick={() => dismissMessage(msg.id)}
              aria-label={t("button.close")}
              className="rounded p-0.5 opacity-70 transition-opacity hover:opacity-100"
            >
              <X className="h-4 w-4" aria-hidden="true" />
            </button>
          </div>
        );
      })}
    </div>
  );
}
