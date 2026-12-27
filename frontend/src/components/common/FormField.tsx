import type { ReactNode } from "react";
import { cn } from "../../lib/utils";
import { Label } from "../ui/Label";

export interface FormFieldAria {
  "aria-invalid"?: true;
  "aria-describedby"?: string;
}

export function getFormFieldAria(htmlFor: string, error?: string, hint?: string): FormFieldAria {
  const ids: string[] = [];
  if (hint) {
    ids.push(`${htmlFor}-hint`);
  }
  if (error) {
    ids.push(`${htmlFor}-error`);
  }
  return {
    "aria-invalid": error ? true : undefined,
    "aria-describedby": ids.length > 0 ? ids.join(" ") : undefined,
  };
}

export interface FormFieldProps {
  htmlFor: string;
  label: string;
  required?: boolean;
  error?: string;
  hint?: string;
  className?: string;
  children: ReactNode;
}

export function FormField({
  htmlFor,
  label,
  required = false,
  error,
  hint,
  className,
  children,
}: FormFieldProps) {
  return (
    <div className={cn("space-y-1", className)}>
      <Label
        htmlFor={htmlFor}
        className={cn(required && "after:ml-0.5 after:text-red-600 after:content-['*']")}
      >
        {label}
      </Label>
      {children}
      {hint && (
        <p id={`${htmlFor}-hint`} className="text-xs text-slate-500">
          {hint}
        </p>
      )}
      {error && (
        <p id={`${htmlFor}-error`} role="alert" className="text-xs text-red-600">
          {error}
        </p>
      )}
    </div>
  );
}
