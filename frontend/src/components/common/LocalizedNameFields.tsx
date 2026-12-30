import type { FieldErrors, FieldValues, Path, UseFormRegister } from "react-hook-form";
import { useTranslation } from "react-i18next";
import { getAppLanguage } from "../../i18n";
import { Input } from "../ui/Input";
import { FormField, getFormFieldAria } from "./FormField";

interface NameFieldsValues extends FieldValues {
  firstName: string;
  lastName?: string;
}

interface LocalizedNameFieldsProps<T extends NameFieldsValues> {
  idPrefix: string;
  register: UseFormRegister<T>;
  errors: FieldErrors<T>;
}

export function LocalizedNameFields<T extends NameFieldsValues>({
  idPrefix,
  register,
  errors,
}: LocalizedNameFieldsProps<T>) {
  const { t } = useTranslation();
  const isJapanese = getAppLanguage() === "ja";
  const firstNameError =
    typeof errors.firstName?.message === "string" ? errors.firstName.message : undefined;
  const lastNameError =
    typeof errors.lastName?.message === "string" ? errors.lastName.message : undefined;

  const firstNameId = `${idPrefix}-first-name`;
  const lastNameId = `${idPrefix}-last-name`;

  const firstNameField = (
    <FormField htmlFor={firstNameId} label={t("user.firstName")} required error={firstNameError}>
      <Input
        id={firstNameId}
        {...getFormFieldAria(firstNameId, firstNameError)}
        {...register("firstName" as Path<T>)}
      />
    </FormField>
  );

  const lastNameField = (
    <FormField htmlFor={lastNameId} label={t("user.lastName")} error={lastNameError}>
      <Input
        id={lastNameId}
        {...getFormFieldAria(lastNameId, lastNameError)}
        {...register("lastName" as Path<T>)}
      />
    </FormField>
  );

  return (
    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
      {isJapanese ? (
        <>
          {lastNameField}
          {firstNameField}
        </>
      ) : (
        <>
          {firstNameField}
          {lastNameField}
        </>
      )}
    </div>
  );
}
