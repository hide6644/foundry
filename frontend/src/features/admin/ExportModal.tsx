import { Download } from "lucide-react";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { useFlashMessages } from "../../components/common/FlashMessageContext";
import { Modal } from "../../components/common/Modal";
import { Button } from "../../components/ui/Button";
import { getAppLanguage } from "../../i18n";
import { downloadBlob } from "../../lib/download";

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
      downloadBlob(blob, `users.${format}`);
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
    <Modal
      open={open}
      title={t("screens.adminUsers.exportTitle")}
      closeLabel={t("button.close")}
      busy={downloading !== null}
      onClose={onClose}
      footer={
        <Button
          type="button"
          variant="ghost"
          size="sm"
          disabled={downloading !== null}
          onClick={onClose}
        >
          {t("button.close")}
        </Button>
      }
    >
      <div className="space-y-4">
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
    </Modal>
  );
}
