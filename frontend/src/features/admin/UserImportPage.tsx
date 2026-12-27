import { useRef, useState, type FormEvent } from "react";
import { Upload } from "lucide-react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { ensureCsrfToken, readCookie } from "../../api/client";
import { extractApiError, type ImportErrorItem, type UserImportResult } from "../../api/types";
import { useFlashMessages } from "../../components/common/FlashMessageContext";
import { AppLayout } from "../../components/layout/AppLayout";
import { Button } from "../../components/ui/Button";
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from "../../components/ui/Card";
import { Input } from "../../components/ui/Input";
import { Label } from "../../components/ui/Label";
import { getAppLanguage } from "../../i18n";

type ImportFileType = "XML" | "EXCEL" | "CSV";

const MAX_FILE_BYTES = 2 * 1024 * 1024;

export function UserImportPage() {
  const { t } = useTranslation();
  const { pushMessage } = useFlashMessages();
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const [fileType, setFileType] = useState<ImportFileType>("XML");
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [importErrors, setImportErrors] = useState<ImportErrorItem[]>([]);
  const [uploading, setUploading] = useState(false);

  const openFilePicker = () => {
    fileInputRef.current?.click();
  };

  const handleFileChange = (file: File | null) => {
    setFormError(null);
    setSelectedFile(file);
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setFormError(null);
    setImportErrors([]);

    if (!selectedFile) {
      setFormError(t("validation.fileRequired"));
      return;
    }
    if (selectedFile.size === 0) {
      setFormError(t("validation.fileRequired"));
      return;
    }
    if (selectedFile.size > MAX_FILE_BYTES) {
      setFormError(t("validation.fileTooLarge"));
      return;
    }

    setUploading(true);
    try {
      let csrfToken = readCookie("XSRF-TOKEN");
      if (!csrfToken) {
        csrfToken = await ensureCsrfToken();
      }
      const formData = new FormData();
      formData.append("fileType", fileType);
      formData.append("file", selectedFile);

      const headers = new Headers({
        "Accept-Language": getAppLanguage(),
      });
      if (csrfToken) {
        headers.set("X-XSRF-TOKEN", csrfToken);
      }

      const response = await fetch("/api/admin/users/import", {
        method: "POST",
        credentials: "same-origin",
        headers,
        body: formData,
      });

      const body = (await response.json().catch(() => null)) as UserImportResult | unknown;
      if (!response.ok) {
        const apiError = extractApiError(body, t("messages.unexpectedError"));
        setFormError(apiError.message);
        return;
      }

      const result = body as UserImportResult;
      if (result.successCount > 0) {
        pushMessage("success", t("screens.adminUserImport.successCount", { count: result.successCount }));
      }
      if (result.errors.length > 0) {
        setImportErrors(result.errors);
        pushMessage("error", t("screens.adminUserImport.partialError"));
      }
    } catch {
      setFormError(t("messages.unexpectedError"));
    } finally {
      setUploading(false);
    }
  };

  const fileTypeOptions: { value: ImportFileType; label: string }[] = [
    { value: "XML", label: "XML" },
    { value: "EXCEL", label: "XLS / XLSX" },
    { value: "CSV", label: "CSV" },
  ];

  return (
    <AppLayout showAdminSidebar>
      <div className="space-y-6">
        <Card>
          <CardHeader>
            <CardTitle>{t("screens.adminUserImport.title")}</CardTitle>
            <CardDescription>{t("screens.adminUserImport.description")}</CardDescription>
          </CardHeader>
          <CardContent>
            <form onSubmit={(e) => void handleSubmit(e)} className="space-y-5" noValidate>
              {formError && (
                <div
                  role="alert"
                  className="rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-800"
                >
                  {formError}
                </div>
              )}

              <fieldset className="space-y-2">
                <legend className="text-sm font-medium text-slate-700">
                  {t("screens.adminUserImport.fileType")}
                </legend>
                <div className="flex flex-wrap gap-4">
                  {fileTypeOptions.map((option) => (
                    <label
                      key={option.value}
                      className="flex items-center gap-2 text-sm text-slate-700"
                    >
                      <input
                        type="radio"
                        name="fileType"
                        value={option.value}
                        checked={fileType === option.value}
                        onChange={() => setFileType(option.value)}
                        className="h-4 w-4 border-slate-300 text-sky-700 focus:ring-sky-600"
                      />
                      <span>{option.label}</span>
                    </label>
                  ))}
                </div>
              </fieldset>

              <div className="space-y-1">
                <Label htmlFor="import-file-display">{t("screens.adminUserImport.file")}</Label>
                <input
                  ref={fileInputRef}
                  data-testid="import-file-input"
                  type="file"
                  accept=".xml,.xls,.xlsx,.csv"
                  className="sr-only"
                  onChange={(e) => handleFileChange(e.target.files?.[0] ?? null)}
                />
                <div className="flex items-center gap-2">
                  <Input
                    id="import-file-display"
                    readOnly
                    value={selectedFile?.name ?? ""}
                    placeholder={t("screens.adminUserImport.noFileSelected")}
                    onClick={openFilePicker}
                    className="cursor-pointer"
                  />
                  <Button type="button" variant="outline" onClick={openFilePicker}>
                    {t("button.browse")}
                  </Button>
                </div>
              </div>

              <div className="flex flex-wrap items-center gap-2 pt-2">
                <Button type="submit" disabled={uploading}>
                  <Upload className="h-4 w-4" aria-hidden="true" />
                  <span>{t("button.upload")}</span>
                </Button>
                <Link to="/admin/master/users">
                  <Button type="button" variant="outline">
                    {t("button.back")}
                  </Button>
                </Link>
              </div>
            </form>
          </CardContent>
        </Card>

        {importErrors.length > 0 && (
          <Card>
            <CardHeader>
              <CardTitle>{t("screens.adminUserImport.errorCaption")}</CardTitle>
            </CardHeader>
            <CardContent>
              <div className="overflow-x-auto rounded-md border border-red-200">
                <table className="min-w-full divide-y divide-red-200 text-sm">
                  <caption className="sr-only">
                    {t("screens.adminUserImport.errorCaption")}
                  </caption>
                  <thead className="bg-red-50">
                    <tr>
                      <th className="px-4 py-2 text-left font-semibold text-red-900">
                        {t("screens.adminUserImport.rowNo")}
                      </th>
                      <th className="px-4 py-2 text-left font-semibold text-red-900">
                        {t("screens.adminUserImport.fieldName")}
                      </th>
                      <th className="px-4 py-2 text-left font-semibold text-red-900">
                        {t("screens.adminUserImport.message")}
                      </th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-red-100 bg-white">
                    {importErrors.map((item, idx) => (
                      <tr key={`${item.rowNo}-${item.fieldName}-${idx}`}>
                        <td className="px-4 py-2 font-mono text-slate-800">{item.rowNo}</td>
                        <td className="px-4 py-2 font-medium text-slate-800">{item.fieldName}</td>
                        <td className="px-4 py-2 text-red-700">{item.message}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </CardContent>
          </Card>
        )}
      </div>
    </AppLayout>
  );
}
