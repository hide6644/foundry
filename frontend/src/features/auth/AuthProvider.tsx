import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  type ReactNode,
} from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useTranslation } from "react-i18next";
import { useNavigate } from "react-router";
import { apiClient, ensureCsrfToken, setUnauthorizedHandler } from "../../api/client";
import type { AuthUser } from "../../api/types";
import { useFlashMessages } from "../../components/common/FlashMessageContext";

export const AUTH_ME_QUERY_KEY = ["auth", "me"] as const;

interface AuthContextValue {
  user: AuthUser | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  isAdmin: boolean;
  setUser: (user: AuthUser | null) => void;
  refreshUser: () => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const { pushMessage } = useFlashMessages();
  const { t } = useTranslation();

  const { data: user = null, isLoading } = useQuery<AuthUser | null>({
    queryKey: AUTH_ME_QUERY_KEY,
    queryFn: async () => {
      const { data, response } = await apiClient.GET("/api/auth/me");
      if (response.status === 401 || !data) {
        return null;
      }
      return data;
    },
    retry: false,
    staleTime: 60_000,
  });

  useEffect(() => {
    void ensureCsrfToken();
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      queryClient.setQueryData(AUTH_ME_QUERY_KEY, null);
      pushMessage("error", t("messages.sessionExpired"));
      navigate("/login", { replace: true });
    });
    return () => {
      setUnauthorizedHandler(null);
    };
  }, [navigate, pushMessage, queryClient, t]);

  const setUser = useCallback(
    (nextUser: AuthUser | null) => {
      queryClient.setQueryData(AUTH_ME_QUERY_KEY, nextUser);
    },
    [queryClient],
  );

  const refreshUser = useCallback(async () => {
    await queryClient.invalidateQueries({ queryKey: AUTH_ME_QUERY_KEY });
  }, [queryClient]);

  const logout = useCallback(async () => {
    try {
      await apiClient.POST("/api/auth/logout");
    } finally {
      queryClient.clear();
      queryClient.setQueryData(AUTH_ME_QUERY_KEY, null);
      navigate("/login", { replace: true });
    }
  }, [navigate, queryClient]);

  const isAuthenticated = user !== null;
  const isAdmin = user?.roles.includes("ROLE_ADMIN") ?? false;

  const value = useMemo(
    () => ({
      user,
      isLoading,
      isAuthenticated,
      isAdmin,
      setUser,
      refreshUser,
      logout,
    }),
    [user, isLoading, isAuthenticated, isAdmin, setUser, refreshUser, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error("useAuth must be used within AuthProvider");
  }
  return ctx;
}
