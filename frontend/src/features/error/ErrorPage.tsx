import { useEffect } from "react";
import { useTranslation } from "react-i18next";
import { Link } from "react-router";
import { buttonVariants } from "../../components/ui/Button";

interface ErrorPageProps {
  status: "403" | "404" | "500";
}

export function ErrorPage({ status }: ErrorPageProps) {
  const { t } = useTranslation();
  const title = t(`error.${status}.title`);
  const appName = t("app.name");

  useEffect(() => {
    document.title = `${title} | ${appName}`;
  }, [appName, title]);

  return (
    <main className="flex min-h-screen flex-col items-center justify-center bg-slate-50 px-6 py-16 text-center text-slate-900">
      <h1 className="text-3xl font-bold tracking-tight text-sky-800">{appName}</h1>
      <p className="mt-4 text-5xl font-extrabold tracking-tight text-slate-300">
        {t(`error.${status}.code`)}
      </p>
      <h2 className="mt-3 text-xl font-semibold text-slate-900">{title}</h2>
      <p className="mt-2 max-w-md text-sm text-slate-600">{t(`error.${status}.heading`)}</p>
      <div className="mt-6 flex items-center gap-3">
        <Link to="/" className={buttonVariants({ variant: "primary" })}>
          {t("button.goHome")}
        </Link>
        <Link to="/login" className={buttonVariants({ variant: "outline" })}>
          {t("button.goLogin")}
        </Link>
      </div>
    </main>
  );
}

export function ForbiddenPage() {
  return <ErrorPage status="403" />;
}

export function NotFoundPage() {
  return <ErrorPage status="404" />;
}

export function ServerErrorPage() {
  return <ErrorPage status="500" />;
}
