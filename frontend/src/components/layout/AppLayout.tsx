import type { ReactNode } from "react";
import { AlertBanner } from "../common/AlertBanner";
import { AdminSidebar } from "./AdminSidebar";
import { Footer } from "./Footer";
import { Header } from "./Header";

export interface AppLayoutProps {
  children: ReactNode;
  showAdminSidebar?: boolean;
}

export function AppLayout({ children, showAdminSidebar = false }: AppLayoutProps) {
  return (
    <div className="flex min-h-screen flex-col bg-slate-50 text-slate-900">
      <Header />
      <main className="mx-auto w-full max-w-7xl flex-1 px-4 py-6 sm:px-6">
        <div className="mb-4">
          <AlertBanner />
        </div>
        {showAdminSidebar ? (
          <div className="flex flex-col gap-6 lg:flex-row lg:items-start">
            <div className="min-w-0 flex-1">{children}</div>
            <AdminSidebar />
          </div>
        ) : (
          children
        )}
      </main>
      <Footer />
    </div>
  );
}
