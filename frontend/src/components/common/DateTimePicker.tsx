import { X } from "lucide-react";
import { useTranslation } from "react-i18next";
import { getAppLanguage } from "../../i18n";
import { formatDateTime } from "../../lib/date";
import { Button } from "../ui/Button";
import { Input } from "../ui/Input";

export interface DateTimePickerProps {
  id: string;
  value: string | null | undefined;
  onChange: (isoValue: string | undefined) => void;
  disabled?: boolean;
}

function isoToLocalInput(iso: string | null | undefined): string {
  if (!iso) {
    return "";
  }
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return "";
  }
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

function localInputToIso(localValue: string): string | undefined {
  if (!localValue) {
    return undefined;
  }
  const date = new Date(localValue);
  if (Number.isNaN(date.getTime())) {
    return undefined;
  }
  return date.toISOString();
}

export function DateTimePicker({ id, value, onChange, disabled }: DateTimePickerProps) {
  const { t } = useTranslation();
  const lang = getAppLanguage();
  const localValue = isoToLocalInput(value);

  return (
    <div className="space-y-1">
      <div className="flex items-center gap-2">
        <Input
          id={id}
          type="datetime-local"
          value={localValue}
          disabled={disabled}
          onChange={(e) => onChange(localInputToIso(e.target.value))}
        />
        {value && !disabled && (
          <Button
            type="button"
            variant="outline"
            size="sm"
            aria-label={t("button.clear")}
            onClick={() => onChange(undefined)}
          >
            <X className="h-4 w-4" aria-hidden="true" />
          </Button>
        )}
      </div>
      {value && (
        <p className="text-xs text-slate-500">
          {formatDateTime(value, lang)}
        </p>
      )}
    </div>
  );
}
