import { Download, X } from "lucide-react";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { getAppLanguage } from "../../i18n";
import { useFlashMessages } from "../../components/common/FlashMessageContext";
import { Button } from "../../components/ui/Button";

type ExportFormat = "xml" | "xlsx" | "csv";

export interface ExportModalProps {
  open: boolean;
  onClose: () => void;
  username?: string;
  email?: string;
}

export function ExportModal({ open, onClose, username, email }: ExportModalProps) {
  const { t } = useTranslation();
  const { pushMessage } = useFlashMessages();
  const [downloading, setDownloading] = useState<ExportFormat | null>(null);

  if (!open) {
    return null;
  }

  const handleDownload = async (format: ExportFormat) => {
    setDownloading(format);
    try {
      const params = new URLSearchParams({ format });
      if (username?.trim()) {
        params.set("username", username.trim());
      }
      if (email?.trim()) {
        params.set("email", email.trim());
      }
      const response = await fetch(`/api/admin/users/export?${params.toString()}`, {
        method: "GET",
        credentials: "same-origin",
        headers: {
          "Accept-Language": getAppLanguage(),
        },
      });
      if (!response.ok) {
        pushMessage("error", t("messages.unexpectedError"));
        return;
      }
      const blob = await response.blob();
      const url = URL.createObjectURL(blob);
      const link = document.createElement("a");
      link.href = url;
      link.download = `users.${format}`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
      onClose();
    } catch {
      pushMessage("error", t("messages.unexpectedError"));
    } finally {
      setDownloading(null);
    }
  };

  const options: { format: ExportFormat; labelKey: string }[] = [
    { format: "xml", labelKey: "screens.adminUsers.formatXml" },
    { format: "xlsx", labelKey: "screens.adminUsers.formatXlsx" },
    { format: "csv", labelKey: "screens.adminUsers.formatCsv" },
  ];

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/40 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="export-modal-title"
    >
      <div className="w-full max-w-sm rounded-lg border border-slate-200 bg-white shadow-xl">
        <div className="flex items-center justify-between border-b border-slate-100 px-5 py-4">
          <h2 id="export-modal-title" className="text-base font-semibold text-slate-900">
            {t("screens.adminUsers.exportTitle")}
          </h2>
          <button
            type="button"
            onClick={onClose}
            aria-label={t("button.close")}
            className="rounded p-1 text-slate-500 hover:bg-slate-100 hover:text-slate-800"
          >
            <X className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>

        <div className="space-y-4 px-5 py-4">
          <p className="text-sm text-slate-600">{t("screens.adminUsers.exportDescription")}</p>
          <div className="flex flex-col gap-2">
            {options.map((opt) => (
              <Button
                key={opt.format}
                type="button"
                variant="outline"
                disabled={downloading !== null}
                onClick={() => void handleDownload(opt.format)}
                className="justify-start"
              >
                <Download className="h-4 w-4" aria-hidden="true" />
                <span>{t(opt.labelKey)}</span>
              </Button>
            ))}
          </div>
        </div>

        <div className="flex justify-end border-t border-slate-100 px-5 py-3">
          <Button type="button" variant="ghost" size="sm" onClick={onClose}>
            {t("button.close")}
          </Button>
        </div>
      </div>
    </div>
  );
}
