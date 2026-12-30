import { Activity, Database, Shield, Users, type LucideIcon } from "lucide-react";

export interface AdminNavItem {
  to: string;
  labelKey: string;
  end?: boolean;
  icon: LucideIcon;
}

export const ADMIN_NAV_ITEMS: readonly AdminNavItem[] = [
  { to: "/admin", labelKey: "nav.adminTop", end: true, icon: Shield },
  { to: "/admin/master", labelKey: "nav.master", end: true, icon: Database },
  { to: "/admin/master/users", labelKey: "nav.users", icon: Users },
  { to: "/admin/active-users", labelKey: "nav.activeUsers", icon: Activity },
];
