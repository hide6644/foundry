import { useEffect, type ReactNode } from "react";
import { useTranslation } from "react-i18next";
import { AlertBanner } from "../common/AlertBanner";
import { AdminSidebar } from "./AdminSidebar";
import { Footer } from "./Footer";
import { Header } from "./Header";

export interface AppLayoutProps {
  children: ReactNode;
  showAdminSidebar?: boolean;
  title?: string;
}

export function AppLayout({ children, showAdminSidebar = false, title }: AppLayoutProps) {
  const { t } = useTranslation();
  const appName = t("app.name");

  useEffect(() => {
    document.title = title ? `${title} | ${appName}` : appName;
  }, [appName, title]);

  return (
    <div className="flex min-h-screen flex-col bg-slate-50 text-slate-900">
      <Header />
      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6">
        <AlertBanner />
        {showAdminSidebar ? (
          <div className="flex flex-col gap-6 lg:flex-row lg:items-start">
            <AdminSidebar />
            <div className="min-w-0 flex-1">{children}</div>
          </div>
        ) : (
          children
        )}
      </main>
      <Footer />
    </div>
  );
}
