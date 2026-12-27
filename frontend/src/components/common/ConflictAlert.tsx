import { useTranslation } from "react-i18next";
import { cn } from "../../lib/utils";
import { Button } from "../ui/Button";

export interface ConflictAlertProps {
  message: string | null;
  hasConflict?: boolean;
  reloadLabel?: string;
  onReload?: () => void;
  className?: string;
}

export function ConflictAlert({
  message,
  hasConflict = false,
  reloadLabel,
  onReload,
  className,
}: ConflictAlertProps) {
  const { t } = useTranslation();

  if (!message) {
    return null;
  }

  return (
    <div
      role="alert"
      className={cn(
        "flex flex-wrap items-center justify-between gap-2 rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-800",
        className,
      )}
    >
      <span>{message}</span>
      {hasConflict && onReload && (
        <Button type="button" size="sm" variant="outline" onClick={onReload}>
          {reloadLabel ?? t("screens.profile.conflictReload")}
        </Button>
      )}
    </div>
  );
}
